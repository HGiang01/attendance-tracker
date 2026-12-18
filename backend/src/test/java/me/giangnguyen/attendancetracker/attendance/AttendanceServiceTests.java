package me.giangnguyen.attendancetracker.attendance;

import me.giangnguyen.attendancetracker.attendance.dto.AttendanceOfficeRequest;
import me.giangnguyen.attendancetracker.attendance.exception.InvalidWorkScheduleException;
import me.giangnguyen.attendancetracker.project.Project;
import me.giangnguyen.attendancetracker.project.Shift;
import me.giangnguyen.attendancetracker.request.Request;
import me.giangnguyen.attendancetracker.schedule.WorkSchedule;
import me.giangnguyen.attendancetracker.schedule.WorkScheduleRepository;
import me.giangnguyen.attendancetracker.user.User;
import me.giangnguyen.attendancetracker.user.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AttendanceServiceTests {
    private final WorkDayRepository days = mock(WorkDayRepository.class);
    private final WorkScheduleRepository schedules = mock(WorkScheduleRepository.class);
    private final AttendanceEventRepository events = mock(AttendanceEventRepository.class);
    private final UserService users = mock(UserService.class);
    private final AttendanceService service = new AttendanceService(days, schedules, events, users);
    private final LocalDate date = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
    private final User user = new User();

    @BeforeEach
    void setUp() {
        user.setId(UUID.randomUUID());
        user.setDefaultWorkMode("OFFICE");
        user.setIsAttendanceRequired(true);
        user.setDefaultProject(new Project());
        user.setDefaultShift(new Shift());
        user.getDefaultShift().setStartTime(LocalTime.of(8, 0));
        when(users.getActiveUser(user.getId())).thenReturn(user);
        when(users.lockActiveUser(user.getId())).thenReturn(user);
    }

    private WorkSchedule schedule(String type) {
        Request request = new Request();
        request.setRequestTypeCode(type);
        WorkSchedule schedule = new WorkSchedule();
        schedule.setRequest(request);
        return schedule;
    }

    private Request approvedSchedule(String type) {
        WorkSchedule schedule = schedule(type);
        when(schedules.findAllByUserIdAndWorkDateAndRequestStatus(user.getId(), date, "APPROVED"))
                .thenReturn(List.of(schedule));
        return schedule.getRequest();
    }

    @ParameterizedTest
    @ValueSource(strings = {"FIELD", "BUSINESS_TRIP"})
    void usesApprovedAssignment(String type) {
        Request request = approvedSchedule(type);
        request.setProject(new Project());
        request.setShift(new Shift());
        when(days.save(any())).thenAnswer(call -> call.getArgument(0));

        WorkDay day = service.getOrCreateWorkDay(user, date);
        assertEquals(type, day.getWorkMode());
        assertSame(request.getProject(), day.getProject());
        assertSame(request.getShift(), day.getShift());
    }

    @Test
    void leaveDoesNotFallBackToDefaultShift() {
        approvedSchedule("LEAVE");
        assertThrows(InvalidWorkScheduleException.class, () -> service.getOrCreateWorkDay(user, date));
        verify(days, never()).save(any());
    }

    @Test
    void existingDayKeepsItsOriginalMode() {
        user.setDefaultWorkMode("FIELD");
        WorkDay original = new WorkDay();
        original.setId(UUID.randomUUID());
        original.setWorkMode("OFFICE");
        when(days.findByUserIdAndWorkDate(user.getId(), date)).thenReturn(Optional.of(original));

        assertEquals("OFFICE", service.getOrCreateWorkDay(user, date).getWorkMode());
        verifyNoInteractions(schedules);
        verify(days, never()).save(any());
    }

    @Test
    void previewsDefaultsWithoutWritingAndRechecksScheduleBeforeFirstEvent() {
        var preview = service.getToday(user.getId());
        assertEquals("OFFICE", preview.workMode());
        assertEquals(LocalTime.of(8, 0), preview.start());
        assertTrue(preview.events().isEmpty());
        verify(days, never()).save(any());

        var request = approvedSchedule("FIELD");
        Project project = new Project();
        project.setName("Survey");
        Shift shift = new Shift();
        shift.setProject(project);
        shift.setStartTime(LocalTime.of(7, 30));
        shift.setEndTime(LocalTime.of(16, 30));
        shift.setBreakStartTime(LocalTime.NOON);
        shift.setBreakEndTime(LocalTime.of(13, 0));
        request.setProject(project);
        request.setShift(shift);
        when(days.save(any())).thenAnswer(call -> call.getArgument(0));
        when(events.save(any())).thenAnswer(call -> call.getArgument(0));

        var result = service.recordAttendance(user.getId(), attendanceRequest());
        assertEquals("FIELD", result.workMode());
        assertEquals("Survey", result.project());
        assertEquals(shift.getStartTime(), result.start());
        assertEquals(shift.getEndTime(), result.end());
        assertEquals(shift.getBreakStartTime(), result.breakStartTime());
        assertEquals(shift.getBreakEndTime(), result.breakEndTime());
        assertEquals(date, result.date());
        assertEquals(1, result.events().size());
        assertEquals(BigDecimal.TEN, result.events().getFirst().latitude());
        assertEquals(BigDecimal.ONE, result.events().getFirst().longitude());
        assertNotNull(result.events().getFirst().time());
    }

    @Test
    void overtimeDoesNotReplaceNormalHours() {
        approvedSchedule("OVERTIME").setOtStartTime(LocalTime.of(18, 0));
        assertEquals(user.getDefaultShift().getStartTime(), service.getToday(user.getId()).start());
    }

    @Test
    void approvedShiftAndOvertimeUseTheAssignedShiftAndProject() {
        WorkSchedule field = schedule("FIELD");
        Shift shift = new Shift();
        Project project = new Project();
        project.setName("Site");
        shift.setProject(project);
        shift.setName("Morning");
        field.getRequest().setShift(shift);
        when(schedules.findAllByUserIdAndWorkDateAndRequestStatus(user.getId(), date, "APPROVED"))
                .thenReturn(List.of(schedule("OVERTIME"), field));

        var result = service.getToday(user.getId());
        assertEquals("FIELD", result.workMode());
        assertEquals("Morning", result.shift());
        assertEquals("Site", result.project());
    }

    @Test
    void conflictingAssignmentsDoNotCreateWorkDay() {
        when(schedules.findAllByUserIdAndWorkDateAndRequestStatus(user.getId(), date, "APPROVED"))
                .thenReturn(List.of(schedule("FIELD"), schedule("BUSINESS_TRIP")));

        assertThrows(InvalidWorkScheduleException.class,
                () -> service.recordAttendance(user.getId(), attendanceRequest()));
        verify(days, never()).save(any());
        verifyNoInteractions(events);
    }

    @Test
    void modeOnlyChangeKeepsDefaultShift() {
        approvedSchedule("BUSINESS_TRIP");
        var result = service.getToday(user.getId());
        assertEquals("BUSINESS_TRIP", result.workMode());
        assertEquals(user.getDefaultShift().getStartTime(), result.start());
    }

    @Test
    void disabledAttendanceDoesNotCreateWorkDay() {
        user.setIsAttendanceRequired(false);
        assertThrows(InvalidWorkScheduleException.class,
                () -> service.recordAttendance(user.getId(), attendanceRequest()));
        verify(days, never()).save(any());
        verifyNoInteractions(events);
    }

    @ParameterizedTest
    @CsvSource({"OFFICE,2", "BUSINESS_TRIP,2", "FIELD,4"})
    void appliesSequenceLimitToRecordedAssignment(String mode, int limit) {
        var day = new WorkDay();
        day.setId(UUID.randomUUID());
        day.setWorkMode(mode);
        day.setWorkDate(date);
        day.setShift(new Shift());
        day.setProject(new Project());
        when(days.findByUserIdAndWorkDate(user.getId(), date)).thenReturn(Optional.of(day));
        var history = new ArrayList<AttendanceEvent>();
        when(events.findByWorkDayIdOrderBySeq(day.getId())).thenReturn(history);
        when(events.save(any())).thenAnswer(call -> {
            AttendanceEvent event = call.getArgument(0);
            history.add(event);
            return event;
        });

        for (int seq = 1; seq <= limit; seq++) {
            var response = service.recordAttendance(user.getId(), attendanceRequest());
            assertEquals(seq, response.events().size());
            assertEquals(seq, response.events().getLast().seq());
            assertEquals(mode, response.workMode());
        }
        assertThrows(InvalidWorkScheduleException.class,
                () -> service.recordAttendance(user.getId(), attendanceRequest()));
        verify(events, times(limit)).save(any());
        verifyNoInteractions(schedules);
    }

    private AttendanceOfficeRequest attendanceRequest() {
        return new AttendanceOfficeRequest(BigDecimal.TEN, BigDecimal.ONE);
    }
}
