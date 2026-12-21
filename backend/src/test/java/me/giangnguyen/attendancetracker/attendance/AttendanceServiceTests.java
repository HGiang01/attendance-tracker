package me.giangnguyen.attendancetracker.attendance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.util.ReflectionTestUtils;

import me.giangnguyen.attendancetracker.attendance.day.WorkDay;
import me.giangnguyen.attendancetracker.attendance.day.WorkDayRepository;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceOfficeRequest;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceResponse;
import me.giangnguyen.attendancetracker.attendance.exception.AttendanceDayNotFoundException;
import me.giangnguyen.attendancetracker.attendance.exception.InvalidWorkScheduleException;
import me.giangnguyen.attendancetracker.attendance.exception.NonWorkingDayException;
import me.giangnguyen.attendancetracker.attendance.schedule.WorkSchedule;
import me.giangnguyen.attendancetracker.attendance.schedule.WorkScheduleRepository;
import me.giangnguyen.attendancetracker.project.Project;
import me.giangnguyen.attendancetracker.project.Shift;
import me.giangnguyen.attendancetracker.request.Request;
import me.giangnguyen.attendancetracker.request.RequestService;
import me.giangnguyen.attendancetracker.user.User;
import me.giangnguyen.attendancetracker.user.UserService;

class AttendanceServiceTests {
    private final WorkDayRepository workDayRepository = mock(WorkDayRepository.class);
    private final WorkScheduleRepository workScheduleRepository = mock(WorkScheduleRepository.class);
    private final AttendanceEventRepository attendanceEventRepository = mock(AttendanceEventRepository.class);
    private final UserService userService = mock(UserService.class);
    private final RequestService requestService = mock(RequestService.class);
    private final UUID id = UUID.randomUUID();
    private final LocalDate date = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
    private final User user = new User();
    private final AttendanceOfficeRequest point = new AttendanceOfficeRequest(BigDecimal.TEN, BigDecimal.ONE);

    private final AttendanceService service = new AttendanceService(
            workDayRepository, workScheduleRepository, attendanceEventRepository, userService, requestService);

    private AttendanceResponse punchAt(String time) {
        var now = date.atTime(LocalTime.parse(time)).atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toOffsetDateTime();
        return service.recordAttendanceAt(user, point, now);
    }

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "punchWindowMinutes", 30);
        user.setId(id);
        user.setDefaultWorkMode("OFFICE");
        user.setIsAttendanceRequired(true);
        user.setDefaultProject(new Project());
        var shift = new Shift();
        shift.setWorkingDays(List.of(date.getDayOfWeek().getValue()));
        shift.setStartTime(LocalTime.of(8, 0));
        shift.setEndTime(LocalTime.of(17, 0));
        shift.setBreakStartTime(LocalTime.NOON);
        shift.setBreakEndTime(LocalTime.of(13, 0));
        user.setDefaultShift(shift);
        when(userService.getActiveUser(id)).thenReturn(user);
        when(userService.lockActiveUser(id)).thenReturn(user);
        when(workDayRepository.save(any())).thenAnswer(call -> {
            WorkDay day = call.getArgument(0);
            day.setId(UUID.randomUUID());
            when(workDayRepository.findByUserIdAndWorkDate(id, date)).thenReturn(Optional.of(day));
            return day;
        });
        when(workScheduleRepository.saveAll(anyList())).thenAnswer(call -> {
            List<WorkSchedule> workSchedules = call.getArgument(0);
            UUID dayId = workSchedules.getFirst().getWorkDay().getId();
            when(workScheduleRepository.findByWorkDayIdAndStatusNotOrderByScheduledTime(dayId, "CANCELLED"))
                    .thenReturn(workSchedules);
            return workSchedules;
        });
        when(attendanceEventRepository.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    void missingDateDoesNotCreateSchedule() {
        var yesterday = date.minusDays(1);
        assertThrows(AttendanceDayNotFoundException.class, () -> service.getUserAttendanceByDate(id, yesterday));
        verify(workDayRepository).findByUserIdAndWorkDate(id, yesterday);
        assertThrows(AttendanceDayNotFoundException.class, () -> service.getUserAttendanceByDate(id, date.plusDays(1)));
        verify(userService, never()).lockActiveUser(id);
        verify(workDayRepository, never()).save(any());
        verifyNoInteractions(requestService);
    }

    @Test
    void dayOffBlocksBothReadingAndPunchingWithoutCreatingRecords() {
        user.getDefaultShift().setWorkingDays(List.of(date.plusDays(1).getDayOfWeek().getValue()));
        assertThrows(NonWorkingDayException.class, () -> service.getUserAttendanceByDate(id, date));
        assertThrows(NonWorkingDayException.class, () -> punchAt("08:00"));
        verify(workDayRepository, never()).save(any());
        verifyNoInteractions(workScheduleRepository, attendanceEventRepository);
    }

    @Test
    void initializesOnceWithoutPunching() {
        var day = service.getUserAttendanceByDate(id, date);
        assertEquals("SCHEDULED", day.status());
        assertEquals(2, day.schedules().size());
        assertNull(day.schedules().getFirst().event());
        assertEquals(day, service.getUserAttendanceByDate(id, date));
        verify(requestService).findApprovedRequestForDate(id, date);
        verify(workDayRepository).save(any());
        verify(workScheduleRepository).saveAll(anyList());
        verify(attendanceEventRepository, never()).save(any());
    }

    @Test
    void recordsOncePerScheduleAndExcludesLunchAndOutsideHours() {
        var entry = punchAt("07:55").schedules().getFirst();
        assertEquals(BigDecimal.TEN, entry.event().latitude());
        assertEquals("ON_TIME", entry.status());
        assertThrows(InvalidWorkScheduleException.class, () -> punchAt("16:30"));
        assertThrows(InvalidWorkScheduleException.class, () -> punchAt("16:59:59"));
        var result = punchAt("17:10");
        assertEquals(480, result.workedMinutes());
        assertEquals("COMPLETED", result.status());
        assertThrows(InvalidWorkScheduleException.class, () -> punchAt("17:11"));
        verify(attendanceEventRepository, times(2)).save(any());
    }

    @Test
    void opensOfficeEntryTwoWindowsBeforeStart() {
        assertThrows(InvalidWorkScheduleException.class, () -> punchAt("06:59:59"));
        assertEquals("EARLY", punchAt("07:00").schedules().getFirst().status());
        verify(attendanceEventRepository, times(1)).save(any());
    }

    @ParameterizedTest
    @CsvSource({
            "07:29:59, EARLY", "07:30, ON_TIME", "08:00, ON_TIME",
            "08:00:01, LATE", "08:30, LATE", "08:30:01, LATE", "16:59:59, LATE"
    })
    void gradesOfficeEntryUntilCheckout(String time, String expectedStatus) {
        var result = punchAt(time);
        assertEquals(expectedStatus, result.schedules().getFirst().status());
        assertEquals("WAITING", result.schedules().getLast().status());
    }

    @ParameterizedTest
    @CsvSource({ "17:00, ON_TIME", "17:30, ON_TIME", "17:30:01, LATE", "23:59:59, LATE" })
    void gradesOfficeCheckoutUntilMidnight(String time, String expectedStatus) {
        punchAt("08:00");
        var result = punchAt(time);
        assertEquals(expectedStatus, result.schedules().getLast().status());
        assertEquals("COMPLETED", result.status());
    }

    @Test
    void missedEntryDoesNotBecomeAnEveningCheckIn() {
        var result = punchAt("17:00");
        assertEquals("MISSED", result.schedules().getFirst().status());
        assertNull(result.schedules().getFirst().event());
        assertEquals("ON_TIME", result.schedules().getLast().status());
        assertEquals("IN_PROGRESS", result.status());
    }

    @Test
    void onlySubtractsOverlappingLunch() {
        punchAt("12:30");
        var result = punchAt("17:00");
        assertEquals("COMPLETED", result.status());
        assertEquals("LATE", result.schedules().getFirst().status());
        assertEquals(240, result.workedMinutes());
    }

    @ParameterizedTest
    @CsvSource({ "FIELD,4", "BUSINESS_TRIP,2" })
    void appliesApprovedRequests(String mode, int count) {
        user.getDefaultShift().setWorkingDays(List.of(date.plusDays(1).getDayOfWeek().getValue()));
        var request = new Request();
        request.setRequestTypeCode(mode);
        var project = new Project();
        project.setName("Site");
        request.setProject(project);
        request.setShift(user.getDefaultShift());
        when(requestService.findApprovedRequestForDate(id, date)).thenReturn(Optional.of(request));
        var result = service.getUserAttendanceByDate(id, date);
        assertEquals("Site", result.project());
        assertEquals(mode, result.workMode());
        assertEquals(count, result.schedules().size());
        assertThrows(InvalidWorkScheduleException.class, () -> punchAt("08:00"));
        verify(attendanceEventRepository, never()).save(any());
    }

    @Test
    void leaveAndDisabledAttendanceDoNotCreateSchedules() {
        var request = new Request();
        request.setRequestTypeCode("LEAVE");
        when(requestService.findApprovedRequestForDate(id, date)).thenReturn(Optional.of(request));
        assertThrows(InvalidWorkScheduleException.class, () -> service.getUserAttendanceByDate(id, date));
        user.setIsAttendanceRequired(false);
        assertThrows(InvalidWorkScheduleException.class, () -> service.recordAttendance(id, point));
        verify(workDayRepository, never()).save(any());
    }
}
