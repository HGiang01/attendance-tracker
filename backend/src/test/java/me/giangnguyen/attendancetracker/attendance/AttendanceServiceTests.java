package me.giangnguyen.attendancetracker.attendance;

import me.giangnguyen.attendancetracker.form.type.FormType;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import me.giangnguyen.attendancetracker.common.exception.InvalidImageException;
import me.giangnguyen.attendancetracker.common.util.ImageStorageUtil;

import me.giangnguyen.attendancetracker.attendance.day.WorkDay;
import me.giangnguyen.attendancetracker.attendance.day.WorkDayRepository;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceRequest;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceResponse;
import me.giangnguyen.attendancetracker.attendance.exception.AttendanceDayNotFoundException;
import me.giangnguyen.attendancetracker.attendance.exception.InvalidWorkScheduleException;
import me.giangnguyen.attendancetracker.attendance.exception.NonWorkingDayException;
import me.giangnguyen.attendancetracker.attendance.schedule.WorkSchedule;
import me.giangnguyen.attendancetracker.attendance.schedule.WorkScheduleRepository;
import me.giangnguyen.attendancetracker.project.Project;
import me.giangnguyen.attendancetracker.project.shift.Shift;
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
    private final AttendanceRequest point = new AttendanceRequest(BigDecimal.TEN, BigDecimal.ONE);

    private final ImageStorageUtil storage = mock(ImageStorageUtil.class);
    private final AttendanceService service = new AttendanceService(
            workDayRepository, workScheduleRepository, attendanceEventRepository, userService, requestService, storage);

    private AttendanceResponse punchAt(String time) {
        var now = date.atTime(LocalTime.parse(time)).atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toOffsetDateTime();
        return service.recordAttendanceAt(user, point, null, now);
    }

    @ParameterizedTest
    @CsvSource({"FIELD,07:30,0,EARLY", "FIELD,11:30,1,EARLY", "FIELD,12:30,2,EARLY",
            "FIELD,17:00,3,DEDICATED", "BUSINESS_TRIP,08:30,0,LATE", "BUSINESS_TRIP,16:30,1,EARLY"})
    void savesPhotoForCurrentScheduleOnly(String mode, String time, int index, String grade) throws Exception {
        user.setDefaultWorkMode(mode);
        var file = new MockMultipartFile("file", new byte[]{1});
        var now = date.atTime(LocalTime.parse(time)).atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toOffsetDateTime();
        when(storage.uploadImage(file, "attendance")).thenReturn("photo.jpg");

        when(storage.getUrl("photo.jpg")).thenReturn("https://example.com/signed");
        var result = service.recordAttendanceAt(user, point, file, now);
        var day = service.getUserAttendanceByDate(id, date);
        assertEquals("https://example.com/signed", day.schedules().get(index).event().photoUrl());
        assertEquals(grade, result.schedules().get(index).status());
        assertEquals(point.latitude(), result.schedules().get(index).event().latitude());
        verify(attendanceEventRepository).save(org.mockito.ArgumentMatchers.argThat(
                event -> "photo.jpg".equals(event.getPhotoUrl())));
        assertThrows(InvalidWorkScheduleException.class, () -> service.recordAttendanceAt(user, point, file, now));
        verify(storage).uploadImage(file, "attendance");
    }

    @Test
    void removesUploadedPhotoWhenPunchRollsBack() throws Exception {
        user.setDefaultWorkMode("FIELD");
        var file = new MockMultipartFile("file", new byte[]{1});
        var now = date.atTime(8, 0).atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toOffsetDateTime();
        when(storage.uploadImage(file, "attendance")).thenReturn("photo.jpg");
        when(attendanceEventRepository.save(any())).thenThrow(new IllegalStateException("save failed"));

        TransactionSynchronizationManager.initSynchronization();
        try {
            assertThrows(IllegalStateException.class, () -> service.recordAttendanceAt(user, point, file, now));
            verify(storage, never()).deleteImage(any());
            for (var callback : TransactionSynchronizationManager.getSynchronizations()) {
                callback.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);
            }
            verify(storage).deleteImage("photo.jpg");
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "punchWindowMinutes", 30);
        ReflectionTestUtils.setField(service, "requiredWorkingMinutes", 480);
        ReflectionTestUtils.setField(service, "graceWindowMinutes", 15);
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
        assertEquals("PENDING", day.status());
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
        var checkIn = punchAt("07:55");
        assertEquals("IN_PROGRESS", checkIn.status());
        var entry = checkIn.schedules().getFirst();
        assertEquals(BigDecimal.TEN, entry.event().latitude());
        assertEquals("EARLY", entry.status());
        assertThrows(InvalidWorkScheduleException.class, () -> punchAt("16:30"));
        assertThrows(InvalidWorkScheduleException.class, () -> punchAt("16:59:59"));
        var result = punchAt("17:10");
        assertEquals(480, result.workedMinutes());
        assertEquals("COMPLETED", result.status());
        assertThrows(InvalidWorkScheduleException.class, () -> punchAt("17:11"));
        verify(attendanceEventRepository, times(2)).save(any());
    }

    @ParameterizedTest
    @CsvSource({"08:14, 466, COMPLETED", "08:15, 465, COMPLETED", "08:15:01, 464, INCOMPLETE"})
    void appliesGraceOnlyToStatus(String entry, int minutes, String status) {
        punchAt(entry);
        var result = punchAt("17:25");
        assertEquals(minutes, result.workedMinutes());
        assertEquals(status, result.status());
    }

    @ParameterizedTest
    @CsvSource({"08:00, 480, COMPLETED", "08:20, 460, INCOMPLETE"})
    void ignoresOvertimeWhenEvaluatingRegularPunches(String entry, int minutes, String status) {
        punchAt(entry);
        var day = workDayRepository.findByUserIdAndWorkDate(id, date).orElseThrow();
        day.setOtMinutes((short) 90);
        var slots = workScheduleRepository.findByWorkDayIdAndStatusNotOrderByScheduledTime(day.getId(), "CANCELLED");
        for (String type : List.of("CHECK_IN", "CHECK_OUT")) {
            var extra = new WorkSchedule();
            extra.setWorkMode("OVERTIME");
            extra.setEventType(type);
            slots.add(extra);
        }
        var result = punchAt("17:00");
        assertEquals(minutes, result.workedMinutes());
        assertEquals(status, result.status());
        assertEquals(90, day.getOtMinutes().intValue());
        assertNull(slots.getLast().getEvent());
    }

    @Test
    void honorsConfiguredRequiredMinutesAndGrace() {
        ReflectionTestUtils.setField(service, "requiredWorkingMinutes", 470);
        ReflectionTestUtils.setField(service, "graceWindowMinutes", 10);
        punchAt("08:20");
        var result = punchAt("17:00");
        assertEquals(460, result.workedMinutes());
        assertEquals("COMPLETED", result.status());
    }

    @Test
    void opensOfficeEntryOneWindowBeforeStart() {
        assertThrows(InvalidWorkScheduleException.class, () -> punchAt("07:29:59"));
        assertEquals("EARLY", punchAt("07:30").schedules().getFirst().status());
        verify(attendanceEventRepository, times(1)).save(any());
    }

    @ParameterizedTest
    @CsvSource({
            "07:30, EARLY", "08:00, EARLY",
            "08:00:01, LATE", "08:30, LATE"
    })
    void gradesOfficeEntryWithinWindow(String time, String expectedStatus) {
        var result = punchAt(time);
        assertEquals(expectedStatus, result.schedules().getFirst().status());
        assertEquals("WAITING", result.schedules().getLast().status());
    }

    @ParameterizedTest
    @CsvSource({ "17:00, DEDICATED", "17:30, DEDICATED", "17:30:01, LATE", "23:59:59, LATE" })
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
        assertEquals("DEDICATED", result.schedules().getLast().status());
        assertEquals("INCOMPLETE", result.status());
    }

    @Test
    void honorsCustomWindowForBothPunches() {
        ReflectionTestUtils.setField(service, "punchWindowMinutes", 10);
        assertThrows(InvalidWorkScheduleException.class, () -> punchAt("07:49:59"));
        assertEquals("EARLY", punchAt("07:50").schedules().getFirst().status());
        assertEquals("LATE", punchAt("17:10:01").schedules().getLast().status());
    }

    @Test
    void rejectsEntryAfterDeadlineWithoutRecordingAnEvent() {
        assertThrows(InvalidWorkScheduleException.class, () -> punchAt("08:30:01"));
        assertThrows(InvalidWorkScheduleException.class, () -> punchAt("12:30"));
        verify(attendanceEventRepository, never()).save(any());
    }

    @ParameterizedTest
    @CsvSource({ "FIELD,4", "BUSINESS_TRIP,2" })
    void appliesApprovedRequests(String mode, int count) {
        user.getDefaultShift().setWorkingDays(List.of(date.plusDays(1).getDayOfWeek().getValue()));
        var request = new Request();
        request.setForm(new me.giangnguyen.attendancetracker.form.Form());
        request.getForm().setType(FormType.valueOf(mode));
        var project = new Project();
        project.setName("Site");
        request.setProject(project);
        request.setShift(user.getDefaultShift());
        when(requestService.findApprovedRequestForDate(id, date)).thenReturn(Optional.of(request));
        var result = service.getUserAttendanceByDate(id, date);
        assertEquals("Site", result.project());
        assertEquals(mode, result.workMode());
        assertEquals(count, result.schedules().size());
        assertThrows(InvalidImageException.class, () -> punchAt("08:00"));
        verifyNoInteractions(storage);
        verify(attendanceEventRepository, never()).save(any());
    }

    @Test
    void leaveAndDisabledAttendanceDoNotCreateSchedules() {
        var request = new Request();
        request.setForm(new me.giangnguyen.attendancetracker.form.Form());
        request.getForm().setType(FormType.LEAVE);
        when(requestService.findApprovedRequestForDate(id, date)).thenReturn(Optional.of(request));
        assertThrows(InvalidWorkScheduleException.class, () -> service.getUserAttendanceByDate(id, date));
        user.setIsAttendanceRequired(false);
        assertThrows(InvalidWorkScheduleException.class, () -> service.recordAttendance(id, point, null));
        verify(workDayRepository, never()).save(any());
    }
}
