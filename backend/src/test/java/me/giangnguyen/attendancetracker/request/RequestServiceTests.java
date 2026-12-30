package me.giangnguyen.attendancetracker.request;

import jakarta.persistence.EntityManager;
import me.giangnguyen.attendancetracker.audit.AuditService;
import me.giangnguyen.attendancetracker.common.util.ImageStorageUtil;
import me.giangnguyen.attendancetracker.form.Form;
import me.giangnguyen.attendancetracker.form.FormService;
import me.giangnguyen.attendancetracker.form.type.FormType;
import me.giangnguyen.attendancetracker.notification.NotificationService;
import me.giangnguyen.attendancetracker.notification.type.NotificationType;
import me.giangnguyen.attendancetracker.project.Project;
import me.giangnguyen.attendancetracker.project.shift.Shift;
import me.giangnguyen.attendancetracker.project.shift.ShiftService;
import me.giangnguyen.attendancetracker.request.approval.RequestApproval;
import me.giangnguyen.attendancetracker.request.approval.RequestApprovalRepository;
import me.giangnguyen.attendancetracker.request.dto.CreateRequest;
import me.giangnguyen.attendancetracker.request.dto.RequestPreviewRequest;
import me.giangnguyen.attendancetracker.request.exception.InvalidRequestException;
import me.giangnguyen.attendancetracker.user.Position;
import me.giangnguyen.attendancetracker.user.User;
import me.giangnguyen.attendancetracker.user.UserService;
import me.giangnguyen.attendancetracker.workflow.WorkflowService;
import me.giangnguyen.attendancetracker.workflow.step.ApprovalStep;
import me.giangnguyen.attendancetracker.workflow.type.WorkflowMatch;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RequestServiceTests {
    @Mock RequestRepository requestRepository;
    @Mock RequestApprovalRepository requestApprovalRepository;
    @Mock me.giangnguyen.attendancetracker.attendance.AttendanceService attendanceService;
    @Mock FormService formService;
    @Mock EntityManager entityManager;
    @Mock UserService userService;
    @Mock ShiftService shiftService;
    @Mock WorkflowService workflowService;
    @Mock ImageStorageUtil imageStorageUtil;
    @Mock NotificationService notificationService;
    @Mock AuditService auditService;
    @InjectMocks RequestService requestService;

    private final UUID formId = UUID.randomUUID();
    private final UUID projectId = UUID.randomUUID();
    private final UUID shiftId = UUID.randomUUID();
    private final Form form = new Form();
    private final User requester = new User();

    @BeforeEach
    void setUp() {
        form.setId(formId);
        Position position = new Position();
        position.setLevel((short) 0);
        requester.setId(UUID.randomUUID());
        requester.setRole("EMPLOYEE");
        requester.setPosition(position);
    }

    @ParameterizedTest
    @EnumSource(FormType.class)
    void linksProjectAndShiftOnlyWhenRequired(FormType type) {
        form.setType(type);
        boolean requiresShift = type == FormType.FIELD || type == FormType.BUSINESS_TRIP;
        boolean requiresProject = requiresShift || type == FormType.OVERTIME;
        Project project = requiresProject ? new Project() : null;
        Shift shift = requiresShift ? new Shift() : null;
        User approver = new User();
        approver.setId(UUID.randomUUID());

        when(userService.lockActiveUser(requester.getId())).thenReturn(requester);
        when(formService.forSubmission(formId, true)).thenReturn(form);
        when(workflowService.firstMatch(eq(formId), anyLong(), any()))
                .thenReturn(new WorkflowMatch(UUID.randomUUID(), 1, BigDecimal.ONE));
        when(userService.findApproverForSubmission(approver.getId(), 1)).thenReturn(Optional.of(approver));
        when(requestRepository.save(any())).thenAnswer(call -> call.getArgument(0));
        if (requiresProject) {
            when(entityManager.getReference(Project.class, projectId)).thenReturn(project);
        }
        if (requiresShift) {
            when(entityManager.getReference(Shift.class, shiftId)).thenReturn(shift);
        }

        requestService.create(requester.getId(), new CreateRequest(formId,
                OffsetDateTime.parse("2040-02-01T08:00:00+07:00"), OffsetDateTime.parse("2040-02-01T17:00:00+07:00"),
                requiresProject ? projectId : null, requiresShift ? shiftId : null, null, approver.getId()), null);

        ArgumentCaptor<Request> saved = ArgumentCaptor.forClass(Request.class);
        verify(requestRepository).save(saved.capture());
        assertSame(form, saved.getValue().getForm());
        assertSame(project, saved.getValue().getProject());
        assertSame(shift, saved.getValue().getShift());
        verifyNotified(approver, NotificationType.APPROVAL_NEEDED);
    }

    @Test
    void notifiesTheNextLevelThenTheRequester() {
        RequestApproval first = pendingApproval(1);
        RequestApproval second = pendingApproval(1);
        RequestApproval last = pendingApproval(2);
        UUID requestId = pendingRequest(first, second, last);

        requestService.decide(first.getApprover().getId(), requestId, true);
        verifyNoInteractions(notificationService);

        requestService.decide(second.getApprover().getId(), requestId, true);
        verifyNotified(last.getApprover(), NotificationType.APPROVAL_NEEDED);

        requestService.decide(last.getApprover().getId(), requestId, true);
        verifyNotified(requester, NotificationType.REQUEST_APPROVED);
        verifyNoMoreInteractions(notificationService);
    }

    @Test
    void notifiesOnlyTheRequesterOfARejection() {
        RequestApproval first = pendingApproval(1);
        UUID requestId = pendingRequest(first, pendingApproval(2));

        requestService.decide(first.getApprover().getId(), requestId, false);

        verifyNotified(requester, NotificationType.REQUEST_REJECTED);
        verifyNoMoreInteractions(notificationService);
    }

    @ParameterizedTest
    @CsvSource({
            // type, start, end, has project, has shift
            "LEAVE, 2040-02-02T08:00:00+07:00, 2040-02-01T17:00:00+07:00, false, false",
            "LATE_EARLY, 2040-02-01T08:00:00+07:00, 2040-02-02T08:00:00+07:00, false, false",
            "OVERTIME, 2040-02-01T18:00:00+07:00, 2040-02-01T18:59:00+07:00, true, false",
            "OVERTIME, 2040-02-01T18:00:00+07:00, 2040-02-01T20:00:00+07:00, false, false",
            "LEAVE, 2040-02-01T08:00:00+07:00, 2040-02-01T17:00:00+07:00, true, false",
            "FIELD, 2040-02-01T08:00:00+07:00, 2040-02-01T17:00:00+07:00, true, false",
            "OVERTIME, 2040-02-01T18:00:00+07:00, 2040-02-01T20:00:00+07:00, true, true"
    })
    void rejectsInvalidDetails(FormType type, OffsetDateTime start, OffsetDateTime end,
                               boolean hasProject, boolean hasShift) {
        assertInvalid(type, new RequestPreviewRequest(formId, start, end,
                hasProject ? projectId : null, hasShift ? shiftId : null));
    }

    @ParameterizedTest
    @CsvSource({
            "LEAVE, 2040-02-01T08:00:00+07:00, 2040-02-03T17:00:00+07:00, 2040-02-04, 72",
            "LEAVE, 2040-02-01T00:00:00+07:00, 2040-02-04T00:00:00+07:00, 2040-02-04, 72",
            "LEAVE, 2040-02-01T17:00:00+07:00, 2040-02-01T08:00:00+07:00, 2040-02-02, 24",
            "FIELD, 2040-02-01T13:00:00+07:00, 2040-02-02T09:00:00+07:00, 2040-02-03, 48",
            "BUSINESS_TRIP, 2040-01-31T17:00:00Z, 2040-02-03T17:00:00Z, 2040-02-04, 72"
    })
    void countsWholeDaysWithoutTheTimeOfDay(FormType type, OffsetDateTime start, OffsetDateTime end,
                                            LocalDate dayAfter, BigDecimal hours) {
        form.setType(type);
        User approver = new User();
        approver.setId(UUID.randomUUID());
        when(userService.lockActiveUser(requester.getId())).thenReturn(requester);
        when(formService.forSubmission(formId, true)).thenReturn(form);
        when(workflowService.firstMatch(eq(formId), anyLong(), argThat(actual -> actual.compareTo(hours) == 0)))
                .thenReturn(new WorkflowMatch(UUID.randomUUID(), 1, hours));
        when(userService.findApproverForSubmission(approver.getId(), 1)).thenReturn(Optional.of(approver));
        boolean isAssignment = type != FormType.LEAVE;

        requestService.create(requester.getId(), new CreateRequest(formId, start, end,
                isAssignment ? projectId : null, isAssignment ? shiftId : null, null, approver.getId()), null);

        ArgumentCaptor<Request> saved = ArgumentCaptor.forClass(Request.class);
        verify(requestRepository).save(saved.capture());
        assertEquals(OffsetDateTime.parse("2040-02-01T00:00:00+07:00"), saved.getValue().getStartAt());
        assertEquals(dayAfter.atStartOfDay(RequestDuration.VIETNAM).toOffsetDateTime(), saved.getValue().getEndAt());
        verify(requestRepository).hasScheduleConflict(requester.getId(), type.name(),
                LocalDate.of(2040, 2, 1), dayAfter.minusDays(1));
    }

    @Test
    void rejectsFieldWorkForManagers() {
        requester.setRole("MANAGER");
        assertInvalid(FormType.FIELD, new RequestPreviewRequest(formId,
                OffsetDateTime.parse("2040-02-01T08:00:00+07:00"), OffsetDateTime.parse("2040-02-01T17:00:00+07:00"),
                projectId, shiftId));
    }

    @ParameterizedTest
    @CsvSource({
            "LATE_EARLY, 08:00, 17:00, FULL_SHIFT_ABSENCE", "LATE_EARLY, 07:00, 18:00, FULL_SHIFT_ABSENCE",
            "LATE_EARLY, 08:00, 16:00,", "OVERTIME, 15:00, 17:00, OVERTIME_DURING_SHIFT",
            "OVERTIME, 07:00, 18:00, OVERTIME_DURING_SHIFT", "OVERTIME, 17:00, 19:00,", "OVERTIME, 06:00, 08:00,"
    })
    void keepsLateEarlyAndOvertimeFromPayingTheShiftTwice(FormType type, String start, String end, String errorCode) {
        Shift shift = new Shift();
        shift.setStartTime(java.time.LocalTime.of(8, 0));
        shift.setEndTime(java.time.LocalTime.of(17, 0));
        form.setType(type);
        when(formService.forSubmission(formId, false)).thenReturn(form);
        when(userService.getActiveUser(requester.getId())).thenReturn(requester);
        when(attendanceService.findPlannedShift(any(), any())).thenReturn(Optional.of(shift));
        var details = new RequestPreviewRequest(formId, OffsetDateTime.parse("2040-02-01T" + start + ":00+07:00"),
                OffsetDateTime.parse("2040-02-01T" + end + ":00+07:00"), type == FormType.OVERTIME ? projectId : null, null);
        if (errorCode == null) {
            when(workflowService.firstMatch(any(), anyLong(), any()))
                    .thenReturn(new WorkflowMatch(UUID.randomUUID(), 1, BigDecimal.ONE));
            assertDoesNotThrow(() -> requestService.preview(requester.getId(), details));
        } else {
            var error = assertThrows(me.giangnguyen.attendancetracker.common.exception.ApplicationException.class,
                    () -> requestService.preview(requester.getId(), details));
            assertEquals(errorCode, error.getErrorCode());
        }
    }

    private RequestApproval pendingApproval(int level) {
        User approver = new User();
        approver.setId(UUID.randomUUID());
        ApprovalStep step = new ApprovalStep();
        step.setApprovalLevel((short) level);
        RequestApproval approval = new RequestApproval();
        approval.setApprover(approver);
        approval.setStep(step);
        approval.setStatus("PENDING");
        return approval;
    }

    private UUID pendingRequest(RequestApproval... approvals) {
        Request request = new Request();
        request.setId(UUID.randomUUID());
        request.setUser(requester);
        request.setForm(form);
        request.setStartAt(OffsetDateTime.parse("2040-02-01T08:00:00+07:00"));
        request.setEndAt(OffsetDateTime.parse("2040-02-01T17:00:00+07:00"));
        when(requestRepository.findPendingRequestForUpdate(request.getId())).thenReturn(Optional.of(request));
        when(requestApprovalRepository.findApprovalsByRequests(List.of(request.getId())))
                .thenReturn(List.of(approvals));
        return request.getId();
    }

    private void verifyNotified(User recipient, NotificationType type) {
        verify(notificationService).notifyAfterCommit(eq(recipient.getId()),
                argThat(notification -> notification.type() == type));
    }

    private void assertInvalid(FormType type, RequestPreviewRequest details) {
        form.setType(type);
        when(formService.forSubmission(formId, false)).thenReturn(form);
        when(userService.getActiveUser(requester.getId())).thenReturn(requester);

        assertThrows(InvalidRequestException.class, () -> requestService.preview(requester.getId(), details));
        verifyNoInteractions(workflowService, shiftService, requestRepository);
    }
}
