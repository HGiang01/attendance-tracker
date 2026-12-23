package me.giangnguyen.attendancetracker.request;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.form.Form;
import me.giangnguyen.attendancetracker.form.FormService;
import me.giangnguyen.attendancetracker.project.Project;
import me.giangnguyen.attendancetracker.project.ProjectService;
import me.giangnguyen.attendancetracker.request.dto.ApproverResponse;
import me.giangnguyen.attendancetracker.request.dto.RequestDraft;
import me.giangnguyen.attendancetracker.request.dto.RequestPreviewResponse;
import me.giangnguyen.attendancetracker.request.dto.SubmitRequest;
import me.giangnguyen.attendancetracker.user.User;
import me.giangnguyen.attendancetracker.user.UserService;
import me.giangnguyen.attendancetracker.workflow.ApprovalStep;
import me.giangnguyen.attendancetracker.workflow.type.WorkflowMatch;
import me.giangnguyen.attendancetracker.workflow.WorkflowService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.UUID;

import static me.giangnguyen.attendancetracker.request.RequestDuration.VIETNAM;

@Service
@RequiredArgsConstructor
public class RequestSubmissionService {
    private final RequestRepository requestRepository;
    private final RequestApprovalRepository requestApprovalRepository;
    private final FormService formService;
    private final EntityManager entityManager;
    private final UserService userService;
    private final ProjectService projectService;
    private final WorkflowService workflowService;

    @Transactional(readOnly = true)
    public RequestPreviewResponse preview(UUID userId, RequestDraft draft) {
        var form = formService.forSubmission(draft.requestTypeId(), false);
        var match = resolve(userService.getActiveUser(userId), draft, form);
        var options = userService.getApprovers(userId, match.approvalLevel()).stream()
                .map(user -> new ApproverResponse(user.getId(), user.getFullName())).toList();
        return new RequestPreviewResponse(match.approvalLevel(), match.hours(), options);
    }

    @Transactional
    public UUID submit(UUID userId, SubmitRequest submission) {
        var draft = submission.draft();
        // Serialize monthly counts for this employee and keep the active workflow stable.
        User user = userService.lockActiveUser(userId);
        var form = formService.forSubmission(draft.requestTypeId(), true);
        var match = resolve(user, draft, form);
        User approver = userService.findApproverForSubmission(submission.approverId(), match.approvalLevel())
                .filter(candidate -> !candidate.getId().equals(userId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST));

        Request request = new Request();
        request.setUser(user);
        request.setForm(form);
        request.setStartAt(draft.startAt());
        request.setEndAt(draft.endAt());
        request.setReason(draft.reason());
        request.setEvidenceUrls(draft.evidenceUrls());
        request.setStatus("PENDING");
        if (draft.projectId() != null) {
            request.setProject(entityManager.getReference(Project.class, draft.projectId()));
        }
        if (draft.shiftId() != null) {
            request.setShift(projectService.getRequestShift(draft.projectId(), draft.shiftId()));
        }
        requestRepository.save(request);

        RequestApproval approval = new RequestApproval();
        approval.setRequest(request);
        approval.setStep(entityManager.getReference(ApprovalStep.class, match.stepId()));
        approval.setApprover(approver);
        approval.setStatus("PENDING");
        requestApprovalRepository.saveAndFlush(approval);
        return request.getId();
    }

    private WorkflowMatch resolve(User user, RequestDraft draft, Form form) {
        if (user.getPosition().getLevel() == 2) {
            throw new AccessDeniedException("Level 2 does not require approval");
        }
        String code = form.getCode();
        validate(user, draft, code);
        var shift = draft.shiftId() == null ? user.getDefaultShift()
                : projectService.getRequestShift(draft.projectId(), draft.shiftId());
        var hours = RequestDuration.hours(draft, code, shift);
        if (hours.signum() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }

        var month = draft.startAt().atZoneSameInstant(VIETNAM).toLocalDate().withDayOfMonth(1).atStartOfDay(VIETNAM);
        long count = 1 + requestRepository.countMonthlyRequestsByUserAndForm(user.getId(), form.getId(), month.toOffsetDateTime(),
                month.plusMonths(1).toOffsetDateTime());

        return workflowService.firstMatch(draft.requestTypeId(), count, hours);
    }

    private void validate(User user, RequestDraft draft, String code) {
        var start = draft.startAt().atZoneSameInstant(VIETNAM).toLocalDate();
        var end = draft.endAt().atZoneSameInstant(VIETNAM).toLocalDate();
        boolean assignment = "FIELD".equals(code) || "BUSINESS_TRIP".equals(code);
        boolean overtime = "OVERTIME".equals(code);
        if (!draft.endAt().isAfter(draft.startAt())
                || (!assignment && !"LEAVE".equals(code) && !start.equals(end))
                || (assignment && !"EMPLOYEE".equals(user.getRole()))
                || assignment != (draft.shiftId() != null)
                || (assignment || overtime) != (draft.projectId() != null)
                || (overtime && Duration.between(draft.startAt(), draft.endAt()).compareTo(Duration.ofHours(1)) < 0)
                || ("ATTENDANCE_ADJUSTMENT".equals(code) && draft.evidenceUrls().isEmpty())
                || (assignment && !draft.evidenceUrls().isEmpty())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }

        if (assignment || overtime || "LEAVE".equals(code)) {
            if (requestRepository.hasScheduleConflict(user.getId(), code, start, end)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT);
            }
        }
    }
}
