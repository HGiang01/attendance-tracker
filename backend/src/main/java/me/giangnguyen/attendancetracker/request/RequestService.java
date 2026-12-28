package me.giangnguyen.attendancetracker.request;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.form.Form;
import me.giangnguyen.attendancetracker.form.FormService;
import me.giangnguyen.attendancetracker.form.type.FormType;
import me.giangnguyen.attendancetracker.project.Project;
import me.giangnguyen.attendancetracker.project.shift.Shift;
import me.giangnguyen.attendancetracker.project.shift.ShiftService;
import me.giangnguyen.attendancetracker.request.approval.RequestApproval;
import me.giangnguyen.attendancetracker.request.approval.RequestApprovalRepository;
import me.giangnguyen.attendancetracker.request.dto.ApproverResponse;
import me.giangnguyen.attendancetracker.request.dto.CreateRequest;
import me.giangnguyen.attendancetracker.request.dto.RequestPreviewRequest;
import me.giangnguyen.attendancetracker.request.dto.RequestPreviewResponse;
import me.giangnguyen.attendancetracker.user.User;
import me.giangnguyen.attendancetracker.user.UserService;
import me.giangnguyen.attendancetracker.workflow.WorkflowService;
import me.giangnguyen.attendancetracker.workflow.step.ApprovalStep;
import me.giangnguyen.attendancetracker.workflow.type.WorkflowMatch;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static me.giangnguyen.attendancetracker.request.RequestDuration.VIETNAM;

@Service
@RequiredArgsConstructor
public class RequestService {
    private final RequestRepository requestRepository;
    private final RequestApprovalRepository requestApprovalRepository;
    private final FormService formService;
    private final EntityManager entityManager;
    private final UserService userService;
    private final ShiftService shiftService;
    private final WorkflowService workflowService;
    private final RequestAttachmentService requestAttachmentService;

    @Transactional(readOnly = true)
    public Optional<Request> findApprovedRequestForDate(UUID userId, LocalDate date) {
        return requestRepository.findApprovedRequestForDate(userId, date);
    }

    public void assignReferences(Request request, Form form, Project project, Shift shift) {
        request.setForm(form);
        request.setProject(project);
        request.setShift(shift);
    }

    @Transactional(readOnly = true)
    public RequestPreviewResponse preview(UUID userId, RequestPreviewRequest draft) {
        var form = formService.forSubmission(draft.formId(), false);
        var match = resolve(userService.getActiveUser(userId), draft, form);
        var options = userService.getApprovers(userId, match.approvalLevel()).stream()
                .map(user -> new ApproverResponse(user.getId(), user.getFullName())).toList();
        return new RequestPreviewResponse(match.approvalLevel(), match.hours(), options);
    }

    @Transactional
    public UUID create(UUID userId, CreateRequest input, MultipartFile file) {
        var draft = new RequestPreviewRequest(input.formId(), input.startAt(), input.endAt(),
                input.projectId(), input.shiftId());
        // Serialize monthly counts for this employee and keep the active workflow stable.
        User user = userService.lockActiveUser(userId);
        var form = formService.forSubmission(draft.formId(), true);
        var match = resolve(user, draft, form);
        User approver = userService.findApproverForSubmission(input.approverId(), match.approvalLevel())
                .filter(candidate -> !candidate.getId().equals(userId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST));

        Request request = new Request();
        request.setUser(user);
        request.setStartAt(draft.startAt());
        request.setEndAt(draft.endAt());
        request.setReason(input.reason());
        request.setEvidenceUrls(requestAttachmentService.store(file));
        request.setStatus("PENDING");
        Project project = draft.projectId() == null ? null : entityManager.getReference(Project.class, draft.projectId());
        Shift shift = draft.shiftId() == null ? null : entityManager.getReference(Shift.class, draft.shiftId());
        assignReferences(request, form, project, shift);
        requestRepository.save(request);

        RequestApproval approval = new RequestApproval();
        approval.setRequest(request);
        approval.setStep(entityManager.getReference(ApprovalStep.class, match.stepId()));
        approval.setApprover(approver);
        approval.setStatus("PENDING");
        requestApprovalRepository.saveAndFlush(approval);
        return request.getId();
    }

    private WorkflowMatch resolve(User user, RequestPreviewRequest draft, Form form) {
        if (user.getPosition().getLevel() == 2) {
            throw new AccessDeniedException("Level 2 does not require approval");
        }
        FormType type = form.getType();
        validate(user, draft, type);
        var hours = RequestDuration.elapsedHours(draft);
        if (hours.signum() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }

        var month = draft.startAt().atZoneSameInstant(VIETNAM).toLocalDate().withDayOfMonth(1).atStartOfDay(VIETNAM);
        long count = 1 + requestRepository.countRequestsByUserAndFormInPeriod(user.getId(), form.getId(), month.toOffsetDateTime(),
                month.plusMonths(1).toOffsetDateTime());

        return workflowService.firstMatch(draft.formId(), count, hours);
    }

    private void validate(User user, RequestPreviewRequest draft, FormType type) {
        var start = draft.startAt().atZoneSameInstant(VIETNAM).toLocalDate();
        var end = draft.endAt().atZoneSameInstant(VIETNAM).toLocalDate();
        boolean assignment = type == FormType.FIELD || type == FormType.BUSINESS_TRIP;
        boolean overtime = type == FormType.OVERTIME;
        if (!draft.endAt().isAfter(draft.startAt())
                || (!assignment && type != FormType.LEAVE && !start.equals(end))
                || (assignment && !"EMPLOYEE".equals(user.getRole()))
                || assignment != (draft.shiftId() != null)
                || (assignment || overtime) != (draft.projectId() != null)
                || (overtime && Duration.between(draft.startAt(), draft.endAt()).compareTo(Duration.ofHours(1)) < 0)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }

        if (assignment) {
            shiftService.getRequestShift(draft.projectId(), draft.shiftId());
        }
        if (assignment || overtime || type == FormType.LEAVE) {
            if (requestRepository.hasScheduleConflict(user.getId(), type.name(), start, end)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT);
            }
        }
    }
}
