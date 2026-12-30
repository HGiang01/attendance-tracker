package me.giangnguyen.attendancetracker.request;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.attendance.AttendanceService;
import me.giangnguyen.attendancetracker.audit.AuditService;
import me.giangnguyen.attendancetracker.audit.type.AuditAction;
import me.giangnguyen.attendancetracker.common.type.StoredFileMonth;
import me.giangnguyen.attendancetracker.common.util.ImageStorageUtil;
import me.giangnguyen.attendancetracker.form.Form;
import me.giangnguyen.attendancetracker.form.FormService;
import me.giangnguyen.attendancetracker.form.type.FormType;
import me.giangnguyen.attendancetracker.notification.NotificationService;
import me.giangnguyen.attendancetracker.notification.dto.RequestNotificationResponse;
import me.giangnguyen.attendancetracker.notification.type.NotificationType;
import me.giangnguyen.attendancetracker.project.Project;
import me.giangnguyen.attendancetracker.project.shift.Shift;
import me.giangnguyen.attendancetracker.project.shift.ShiftService;
import me.giangnguyen.attendancetracker.request.approval.RequestApproval;
import me.giangnguyen.attendancetracker.request.approval.RequestApprovalRepository;
import me.giangnguyen.attendancetracker.request.dto.ApproverResponse;
import me.giangnguyen.attendancetracker.request.dto.CreateRequest;
import me.giangnguyen.attendancetracker.request.dto.PendingApprovalResponse;
import me.giangnguyen.attendancetracker.request.dto.RequestDecisionResponse;
import me.giangnguyen.attendancetracker.request.dto.RequestPreviewRequest;
import me.giangnguyen.attendancetracker.request.dto.RequestPreviewResponse;
import me.giangnguyen.attendancetracker.request.dto.SentRequestResponse;
import me.giangnguyen.attendancetracker.request.exception.FullShiftAbsenceException;
import me.giangnguyen.attendancetracker.request.exception.InvalidApproverException;
import me.giangnguyen.attendancetracker.request.exception.OvertimeDuringShiftException;
import me.giangnguyen.attendancetracker.request.exception.InvalidRequestException;
import me.giangnguyen.attendancetracker.request.exception.PendingApprovalNotFoundException;
import me.giangnguyen.attendancetracker.request.exception.PendingRequestNotFoundException;
import me.giangnguyen.attendancetracker.request.exception.RequestScheduleConflictException;
import me.giangnguyen.attendancetracker.request.type.PendingApprovalCount;
import me.giangnguyen.attendancetracker.request.type.MonthRequestCount;
import me.giangnguyen.attendancetracker.user.User;
import me.giangnguyen.attendancetracker.user.UserService;
import me.giangnguyen.attendancetracker.workflow.WorkflowService;
import me.giangnguyen.attendancetracker.workflow.step.ApprovalStep;
import me.giangnguyen.attendancetracker.workflow.type.WorkflowMatch;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static me.giangnguyen.attendancetracker.request.RequestDuration.VIETNAM;

@Service
@RequiredArgsConstructor
public class RequestService {
    private static final DateTimeFormatter AUDIT_TIME = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

    private final RequestRepository requestRepository;
    private final RequestApprovalRepository requestApprovalRepository;
    private final AttendanceService attendanceService;
    private final FormService formService;
    private final EntityManager entityManager;
    private final UserService userService;
    private final ShiftService shiftService;
    private final WorkflowService workflowService;
    private final ImageStorageUtil imageStorageUtil;
    private final NotificationService notificationService;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public List<SentRequestResponse> getSentRequests(UUID userId) {
        List<Request> requests = requestRepository.findSentRequestsByUser(userId);
        Map<UUID, List<RequestDecisionResponse>> decisions = getDecisions(requests);

        return requests.stream()
                .map(request -> {
                    Project project = request.getProject();
                    return new SentRequestResponse(request.getId(), request.getForm().getType(),
                            request.getForm().getName(), request.getStartAt(), request.getEndAt(), request.getReason(),
                            project == null ? null : project.getName(),
                            project == null ? null : project.getLocation(),
                            imageStorageUtil.getRequestAttachmentUrls(request.getAttachmentKeys()), request.getStatus(),
                            decisions.getOrDefault(request.getId(), List.of()), request.getCreatedAt());
                })
                .toList();
    }

    @PreAuthorize("hasRole('MANAGER')")
    @Transactional(readOnly = true)
    public List<PendingApprovalResponse> getPendingApprovals(UUID approver) {
        List<Request> requests = requestRepository.findRequestsAwaitingApprover(approver);
        Map<UUID, List<RequestDecisionResponse>> decisions = getDecisions(requests);

        return requests.stream()
                .map(request -> {
                    Project project = request.getProject();
                    return new PendingApprovalResponse(request.getId(), request.getForm().getType(),
                            request.getUser().getFullName(), request.getUser().getPosition().getName(),
                            request.getForm().getName(), request.getStartAt(), request.getEndAt(), request.getReason(),
                            project == null ? null : project.getName(),
                            project == null ? null : project.getLocation(),
                            imageStorageUtil.getRequestAttachmentUrls(request.getAttachmentKeys()),
                            decisions.getOrDefault(request.getId(), List.of()));
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public RequestPreviewResponse preview(UUID userId, RequestPreviewRequest input) {
        Form form = formService.forSubmission(input.formId(), false);
        RequestPreviewRequest details = new RequestPreviewRequest(input.formId(),
                RequestDuration.periodStart(form.getType(), input.startAt()),
                RequestDuration.periodEnd(form.getType(), input.endAt()), input.projectId(), input.shiftId());
        User requester = userService.getActiveUser(userId);

        validateRequest(requester, form.getType(), details);
        WorkflowMatch workflowMatch = findMatchingWorkflow(userId, details);

        List<ApproverResponse> approvers = userService.getApprovers(userId, workflowMatch.approvalLevel()).stream()
                .map(approver -> new ApproverResponse(approver.getId(), approver.getFullName()))
                .toList();
        return new RequestPreviewResponse(workflowMatch.approvalLevel(), workflowMatch.hours(), approvers);
    }

    @Transactional
    public UUID create(UUID userId, CreateRequest input, MultipartFile file) {
        // Lock the employee and form so the monthly count and workflow cannot change while saving.
        User requester = userService.lockActiveUser(userId);
        Form form = formService.forSubmission(input.formId(), true);
        RequestPreviewRequest details = new RequestPreviewRequest(input.formId(),
                RequestDuration.periodStart(form.getType(), input.startAt()),
                RequestDuration.periodEnd(form.getType(), input.endAt()), input.projectId(), input.shiftId());

        validateRequest(requester, form.getType(), details);
        WorkflowMatch workflowMatch = findMatchingWorkflow(userId, details);
        User approver = userService.findApproverForSubmission(input.approverId(), workflowMatch.approvalLevel())
                .filter(candidate -> !candidate.getId().equals(userId))
                .orElseThrow(InvalidApproverException::new);

        Request request = new Request();
        request.setUser(requester);
        request.setForm(form);
        request.setStartAt(details.startAt());
        request.setEndAt(details.endAt());
        request.setReason(input.reason());
        request.setAttachmentKeys(file == null || file.isEmpty()
                ? List.of()
                : List.of(imageStorageUtil.uploadRequestAttachment(file, attachmentName(form, requester))));
        request.setStatus("PENDING");
        // getReference links by ID without loading the project or shift.
        if (input.projectId() != null) {
            request.setProject(entityManager.getReference(Project.class, input.projectId()));
        }
        if (input.shiftId() != null) {
            request.setShift(entityManager.getReference(Shift.class, input.shiftId()));
        }
        requestRepository.save(request);

        RequestApproval approval = new RequestApproval();
        approval.setRequest(request);
        approval.setStep(entityManager.getReference(ApprovalStep.class, workflowMatch.stepId()));
        approval.setApprover(approver);
        approval.setStatus("PENDING");
        requestApprovalRepository.saveAndFlush(approval);
        notifyAfterCommit(approver, NotificationType.APPROVAL_NEEDED, request);

        return request.getId();
    }

    @PreAuthorize("hasRole('MANAGER')")
    @Transactional
    public List<LocalDate> decide(UUID approver, UUID requestId, boolean approve) {
        // Lock the request so approvers deciding at the same time see each other's decision.
        Request request = requestRepository.findPendingRequestForUpdate(requestId)
                .orElseThrow(PendingApprovalNotFoundException::new);
        List<RequestApproval> pendingApprovals = requestApprovalRepository.findApprovalsByRequests(List.of(requestId))
                .stream().filter(approval -> "PENDING".equals(approval.getStatus())).toList();
        // Approvals are ordered by level, so the first pending one tells whose turn it is.
        Short currentLevel = pendingApprovals.isEmpty()
                ? null : pendingApprovals.getFirst().getStep().getApprovalLevel();
        List<RequestApproval> decisions = pendingApprovals.stream()
                .filter(approval -> approval.getApprover().getId().equals(approver)
                        && approval.getStep().getApprovalLevel().equals(currentLevel))
                .toList();
        if (decisions.isEmpty()) {
            throw new PendingApprovalNotFoundException();
        }

        String status = approve ? "APPROVED" : "REJECTED";
        var now = OffsetDateTime.now();
        decisions.forEach(decision -> {
            decision.setStatus(status);
            decision.setDecidedAt(now);
        });

        List<LocalDate> unchangedDates = List.of();
        // One rejection closes the request. Approval needs every approver.
        if (!approve || decisions.size() == pendingApprovals.size()) {
            request.setStatus(status);
            request.setClosedAt(now);
            if (approve) {
                unchangedDates = attendanceService.applyApprovedRequest(request);
            }
            notifyAfterCommit(request.getUser(),
                    approve ? NotificationType.REQUEST_APPROVED : NotificationType.REQUEST_REJECTED, request);
        } else {
            notifyNextLevel(request, pendingApprovals, currentLevel);
        }
        Map<String, String> auditValues = periodValues(request);
        auditValues.put("decision", status);
        auditValues.put("status", request.getStatus());
        auditService.recordChange(decisions.getFirst().getApprover(),
                approve ? AuditAction.REQUEST_APPROVED : AuditAction.REQUEST_REJECTED,
                requestId, auditName(request), Map.of("status", "PENDING"), auditValues);
        requestApprovalRepository.flush();
        return unchangedDates;
    }

    @Transactional
    public void delete(UUID userId, UUID requestId) {
        // Take the same lock as a decision so a request cannot be approved and deleted at once.
        Request request = requestRepository.findPendingRequestForUpdate(requestId)
                .filter(pending -> pending.getUser().getId().equals(userId))
                .orElseThrow(PendingRequestNotFoundException::new);

        Map<String, String> auditValues = periodValues(request);
        auditValues.put("status", request.getStatus());
        auditService.recordChange(request.getUser(), AuditAction.REQUEST_DELETED, requestId, auditName(request),
                auditValues, Map.of());
        requestApprovalRepository.deleteAll(
                requestApprovalRepository.findApprovalsByRequests(List.of(requestId)));
        requestRepository.delete(request);
        request.getAttachmentKeys().forEach(imageStorageUtil::deleteImageAfterCommit);
    }

    /** Approvers without pending requests are missing from the result. */
    @Transactional(readOnly = true)
    public Map<UUID, Long> countPendingApprovals(Collection<UUID> approverIds) {
        return requestApprovalRepository.countPendingApprovalsByApprovers(approverIds).stream()
                .collect(Collectors.toMap(PendingApprovalCount::approverId, PendingApprovalCount::count));
    }

    /** Counts what deleteRequestsByMonth would delete. */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public MonthRequestCount countRequestsByMonth(YearMonth month) {
        return requestRepository.countRequestsEndingInPeriod(startOf(month), startOf(month.plusMonths(1)));
    }

    /** Deletes requests whose last day is in the month and returns the keys of their files. */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(propagation = Propagation.MANDATORY)
    public List<String> deleteRequestsByMonth(YearMonth month) {
        // Take the same lock as a decision so a request cannot be approved and deleted at once.
        List<Request> requests = requestRepository.findRequestsEndingInPeriodForUpdate(
                startOf(month), startOf(month.plusMonths(1)));
        List<UUID> requestIds = requests.stream().map(Request::getId).toList();

        requestApprovalRepository.deleteApprovalsByRequests(requestIds);
        requestRepository.deleteAllByIdInBatch(requestIds);
        return requests.stream().flatMap(request -> request.getAttachmentKeys().stream()).toList();
    }

    /** Maps every attachment key to the month of the request's last day. */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public Map<String, YearMonth> getMonthsByAttachmentKey() {
        return requestRepository.findAttachmentMonths().stream()
                .collect(Collectors.toMap(StoredFileMonth::objectKey, file -> YearMonth.parse(file.month()),
                        (first, second) -> first));
    }

    private OffsetDateTime startOf(YearMonth month) {
        return month.atDay(1).atStartOfDay(VIETNAM).toOffsetDateTime();
    }

    private String auditName(Request request) {
        return request.getForm().getName() + " – " + request.getUser().getFullName();
    }

    private Map<String, String> periodValues(Request request) {
        Map<String, String> values = new HashMap<>();
        values.put("startAt", AUDIT_TIME.format(request.getStartAt().atZoneSameInstant(VIETNAM)));
        values.put("endAt", AUDIT_TIME.format(request.getEndAt().atZoneSameInstant(VIETNAM)));
        return values;
    }

    /** Tells the next approvers it is their turn once nobody at the current level is left to decide. */
    private void notifyNextLevel(Request request, List<RequestApproval> approvals, Short currentLevel) {
        List<RequestApproval> remainingApprovals = approvals.stream()
                .filter(approval -> "PENDING".equals(approval.getStatus())).toList();
        Short nextLevel = remainingApprovals.getFirst().getStep().getApprovalLevel();
        if (nextLevel.equals(currentLevel)) {
            return;
        }

        remainingApprovals.stream()
                .filter(approval -> approval.getStep().getApprovalLevel().equals(nextLevel))
                .map(RequestApproval::getApprover)
                .distinct()
                .forEach(approver -> notifyAfterCommit(approver, NotificationType.APPROVAL_NEEDED, request));
    }

    private void notifyAfterCommit(User recipient, NotificationType type, Request request) {
        notificationService.notifyAfterCommit(recipient.getId(), new RequestNotificationResponse(type,
                request.getId(), request.getForm().getType(), request.getUser().getFullName()));
    }

    /** Groups the decision of every approver by request, lowest level first. */
    private Map<UUID, List<RequestDecisionResponse>> getDecisions(List<Request> requests) {
        List<UUID> requestIds = requests.stream().map(Request::getId).toList();
        return requestApprovalRepository.findApprovalsByRequests(requestIds).stream()
                .collect(Collectors.groupingBy(approval -> approval.getRequest().getId(),
                        Collectors.mapping(approval -> new RequestDecisionResponse(
                                approval.getStep().getApprovalLevel(), approval.getApprover().getFullName(),
                                approval.getStatus()), Collectors.toList())));
    }

    // Example: LateEarly_NguyenVanA_20261130
    private String attachmentName(Form form, User requester) {
        return ImageStorageUtil.buildFileName(form.getType().name().toLowerCase(Locale.ROOT),
                requester.getFullName(), LocalDate.now(VIETNAM).format(DateTimeFormatter.BASIC_ISO_DATE));
    }

    private void validateRequest(User requester, FormType type, RequestPreviewRequest details) {
        if (requester.getPosition().getLevel() == 2) {
            throw new AccessDeniedException("Level 2 does not require approval");
        }

        boolean usesWholeDays = RequestDuration.usesWholeDays(type);
        boolean isOvertime = type == FormType.OVERTIME;
        boolean isAssignment = type == FormType.FIELD || type == FormType.BUSINESS_TRIP;
        LocalDate startDate = details.startAt().atZoneSameInstant(VIETNAM).toLocalDate();
        // Whole-day requests end at midnight after their last day.
        LocalDate endDate = (usesWholeDays ? details.endAt().minusNanos(1) : details.endAt()).atZoneSameInstant(VIETNAM).toLocalDate();

        // Time: only leave and assignments may span several days, and overtime lasts at least one hour.
        if (RequestDuration.elapsedHours(details).signum() <= 0) {
            throw new InvalidRequestException();
        }
        if (!usesWholeDays && !startDate.equals(endDate)) {
            throw new InvalidRequestException();
        }
        if (isOvertime && details.endAt().isBefore(details.startAt().plusHours(1))) {
            throw new InvalidRequestException();
        }

        // Project and shift: assignments need both, overtime needs only a project, other types need neither.
        if ((details.projectId() != null) != (isAssignment || isOvertime)
                || (details.shiftId() != null) != isAssignment) {
            throw new InvalidRequestException();
        }
        if (isAssignment) {
            if (!"EMPLOYEE".equals(requester.getRole())) {
                throw new InvalidRequestException();
            }
            shiftService.getRequestShift(details.projectId(), details.shiftId());
        }

        // Hours: a late or early request leaves part of the shift to work, and overtime stays outside it.
        if (type == FormType.LATE_EARLY || isOvertime) {
            LocalTime start = details.startAt().atZoneSameInstant(VIETNAM).toLocalTime();
            LocalTime end = details.endAt().atZoneSameInstant(VIETNAM).toLocalTime();
            attendanceService.findPlannedShift(requester, startDate).ifPresent(shift -> {
                if (isOvertime && start.isBefore(shift.getEndTime()) && end.isAfter(shift.getStartTime())) {
                    throw new OvertimeDuringShiftException();
                }
                if (!isOvertime && !start.isAfter(shift.getStartTime()) && !end.isBefore(shift.getEndTime())) {
                    throw new FullShiftAbsenceException();
                }
            });
        }

        // Schedule: these types cannot share a day with a conflicting pending or approved request.
        // Only one late or early request is allowed per day, so two cannot add up to a whole shift.
        if (type != FormType.ATTENDANCE_ADJUSTMENT
                && requestRepository.hasScheduleConflict(requester.getId(), type.name(), startDate, endDate)) {
            throw new RequestScheduleConflictException();
        }
    }

    private WorkflowMatch findMatchingWorkflow(UUID userId, RequestPreviewRequest details) {
        ZonedDateTime monthStart = details.startAt().atZoneSameInstant(VIETNAM).toLocalDate()
                .withDayOfMonth(1).atStartOfDay(VIETNAM);
        long previousRequests = requestRepository.countRequestsByUserAndFormInPeriod(userId, details.formId(),
                monthStart.toOffsetDateTime(), monthStart.plusMonths(1).toOffsetDateTime());

        return workflowService.firstMatch(details.formId(), previousRequests + 1, RequestDuration.elapsedHours(details));
    }
}
