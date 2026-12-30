package me.giangnguyen.attendancetracker.attendance;

import me.giangnguyen.attendancetracker.attendance.setting.AttendanceSettings;
import me.giangnguyen.attendancetracker.attendance.setting.AttendanceSettingsRepository;
import me.giangnguyen.attendancetracker.audit.AuditService;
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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.mock.web.MockMultipartFile;
import me.giangnguyen.attendancetracker.common.exception.InvalidImageException;
import me.giangnguyen.attendancetracker.common.util.ImageStorageUtil;

import me.giangnguyen.attendancetracker.attendance.day.WorkDay;
import me.giangnguyen.attendancetracker.attendance.day.WorkDayRepository;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceRequest;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceResponse;
import me.giangnguyen.attendancetracker.attendance.exception.AttendanceDayNotFoundException;
import me.giangnguyen.attendancetracker.attendance.exception.InvalidWorkScheduleException;
import me.giangnguyen.attendancetracker.attendance.exception.LeaveDayException;
import me.giangnguyen.attendancetracker.attendance.exception.NonWorkingDayException;
import me.giangnguyen.attendancetracker.attendance.schedule.WorkSchedule;
import me.giangnguyen.attendancetracker.attendance.schedule.WorkScheduleRepository;
import me.giangnguyen.attendancetracker.consent.ConsentService;
import me.giangnguyen.attendancetracker.project.Project;
import me.giangnguyen.attendancetracker.project.shift.Shift;
import me.giangnguyen.attendancetracker.project.shift.ShiftService;
import me.giangnguyen.attendancetracker.request.Request;
import me.giangnguyen.attendancetracker.request.RequestRepository;
import me.giangnguyen.attendancetracker.request.limit.RequestLimitService;
import me.giangnguyen.attendancetracker.user.User;
import me.giangnguyen.attendancetracker.user.UserService;

class AttendanceServiceTests {
    private final WorkDayRepository workDayRepository = mock(WorkDayRepository.class);
    private final WorkScheduleRepository workScheduleRepository = mock(WorkScheduleRepository.class);
    private final AttendanceEventRepository attendanceEventRepository = mock(AttendanceEventRepository.class);
    private final RequestRepository requestRepository = mock(RequestRepository.class);
    private final RequestLimitService requestLimitService = mock(RequestLimitService.class);
    private final ShiftService shiftService = mock(ShiftService.class);
    private final UserService userService = mock(UserService.class);
    private final UUID id = UUID.randomUUID();
    private final LocalDate date = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
    private final User user = new User();
    private final AttendanceRequest point = new AttendanceRequest(BigDecimal.TEN, BigDecimal.ONE);

    private final ImageStorageUtil storage = mock(ImageStorageUtil.class);
    private final AttendanceSettingsRepository attendanceSettingsRepository = mock(AttendanceSettingsRepository.class);
    private final AttendanceService service = new AttendanceService(
            workDayRepository, workScheduleRepository, attendanceEventRepository, requestRepository, requestLimitService,
            shiftService, userService, mock(ConsentService.class), storage, attendanceSettingsRepository,
            mock(AuditService.class));

    private void useSettings(int graceWindowMinutes, int punchWindowMinutes) {
        AttendanceSettings settings = new AttendanceSettings();
        settings.setOfficeRadiusMeters(20);
        settings.setGraceWindowMinutes((short) graceWindowMinutes);
        settings.setPunchWindowMinutes((short) punchWindowMinutes);
        when(attendanceSettingsRepository.findSettings()).thenReturn(Optional.of(settings));
    }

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
        String name = "NguyenVanA_" + date.toString().replace("-", "")
                + ("FIELD".equals(mode) ? "_NN_BenCat" : "_CT_HoChiMinh");
        when(storage.uploadImage(file, name)).thenReturn("photo.jpg");

        when(storage.getUrl("photo.jpg")).thenReturn("https://example.com/signed");
        var result = service.recordAttendanceAt(user, point, file, now);
        var day = service.getUserAttendanceByDate(id, date);
        assertEquals("https://example.com/signed", day.schedules().get(index).event().photoUrl());
        assertEquals(grade, result.schedules().get(index).status());
        assertEquals(point.latitude(), result.schedules().get(index).event().latitude());
        verify(attendanceEventRepository).save(org.mockito.ArgumentMatchers.argThat(
                event -> "photo.jpg".equals(event.getPhotoUrl())));
        assertThrows(InvalidWorkScheduleException.class, () -> service.recordAttendanceAt(user, point, file, now));
        verify(storage).uploadImage(file, name);
    }

    @BeforeEach
    void setUp() {
        useSettings(15, 30);
        ReflectionTestUtils.setField(service, "requiredWorkingMinutes", 480);
        user.setId(id);
        user.setDefaultWorkMode("OFFICE");
        user.setIsAttendanceRequired(true);
        user.setFullName("Nguyễn Văn A");
        var defaultProject = new Project();
        defaultProject.setName("Bến Cát");
        defaultProject.setLocation("Gò Vấp, Thành phố Hồ Chí Minh");
        user.setDefaultProject(defaultProject);
        var shift = new Shift();
        shift.setWorkingDays(List.of(date.getDayOfWeek().getValue()));
        shift.setStartTime(LocalTime.of(8, 0));
        shift.setEndTime(LocalTime.of(17, 0));
        shift.setBreakStartTime(LocalTime.NOON);
        shift.setBreakEndTime(LocalTime.of(13, 0));
        user.setDefaultShift(shift);
        when(requestLimitService.getPaidMinutes(any(), any())).thenReturn(480);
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
            var saved = new ArrayList<>(workScheduleRepository
                    .findByWorkDayIdAndStatusNotOrderByScheduledTime(dayId, "CANCELLED"));
            saved.addAll(workSchedules);
            saved.sort(Comparator.comparing(WorkSchedule::getScheduledTime));
            when(workScheduleRepository.findByWorkDayIdAndStatusNotOrderByScheduledTime(dayId, "CANCELLED"))
                    .thenAnswer(query -> saved.stream()
                            .filter(slot -> !"CANCELLED".equals(slot.getStatus()))
                            .collect(java.util.stream.Collectors.toCollection(ArrayList::new)));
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
            extra.setWorkDay(day);
            extra.setScheduledTime(date.atTime(18, 0).atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toOffsetDateTime());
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
        useSettings(10, 30);
        punchAt("08:20");
        // The day keeps the grace window it was created with.
        useSettings(0, 30);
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
        useSettings(15, 10);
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

    private Request approvedRequest(FormType type, String start, String end) {
        var request = new Request();
        request.setUser(user);
        request.setForm(new me.giangnguyen.attendancetracker.form.Form());
        request.getForm().setType(type);
        request.setStartAt(date.atTime(LocalTime.parse(start)).atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toOffsetDateTime());
        request.setEndAt(date.atTime(LocalTime.parse(end)).atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toOffsetDateTime());
        return request;
    }

    private void approveTimeCredits(Request... requests) {
        when(requestRepository.findApprovedTimeCreditsByUser(any(), any(), any())).thenReturn(List.of(requests));
        for (var request : requests) {
            service.applyApprovedRequest(request);
        }
    }

    private WorkDay savedDay() {
        return workDayRepository.findByUserIdAndWorkDate(id, date).orElseThrow();
    }

    private List<String> scheduledTimes(AttendanceResponse day) {
        return day.schedules().stream()
                .map(slot -> slot.scheduledTime().atZoneSameInstant(ZoneId.of("Asia/Ho_Chi_Minh")).toLocalTime().toString())
                .toList();
    }

    @ParameterizedTest
    @CsvSource({ "FIELD,4", "BUSINESS_TRIP,2" })
    void appliesApprovedAssignmentsOnDaysOff(String mode, int count) {
        user.getDefaultShift().setWorkingDays(List.of(date.plusDays(1).getDayOfWeek().getValue()));
        var request = approvedRequest(FormType.valueOf(mode), "08:00", "17:00");
        var project = new Project();
        project.setName("Site");
        request.setProject(project);
        request.setShift(user.getDefaultShift());
        service.applyApprovedRequest(request);
        var result = service.getUserAttendanceByDate(id, date);
        assertEquals("Site", result.project());
        assertEquals(mode, result.workMode());
        assertEquals(count, result.schedules().size());
        assertThrows(InvalidImageException.class, () -> punchAt("08:00"));
        verifyNoInteractions(storage);
        verify(attendanceEventRepository, never()).save(any());
    }

    @Test
    void keepsRecordedPunchesWhenAnAssignmentIsApprovedLater() {
        punchAt("08:00");
        var request = approvedRequest(FormType.FIELD, "08:00", "17:00");
        request.setProject(user.getDefaultProject());
        request.setShift(user.getDefaultShift());
        service.applyApprovedRequest(request);
        assertEquals("OFFICE", service.getUserAttendanceByDate(id, date).workMode());
    }

    // Columns: absence, punches (- for none), credited minutes on approval, final minutes and status.
    @ParameterizedTest
    @CsvSource({
            "LATE_EARLY, 08:00, 09:00, 09:00, 17:00, 60, 480, COMPLETED",
            "LATE_EARLY, 08:00, 09:00, 08:30, 17:00, 60, 480, COMPLETED",
            "LATE_EARLY, 08:00, 09:00, 09:30, 17:00, 60, 450, INCOMPLETE",
            "LATE_EARLY, 15:00, 17:00, 08:00, 15:00, 120, 480, COMPLETED",
            "LATE_EARLY, 15:00, 17:00, 08:00, 17:00, 120, 480, COMPLETED",
            "LEAVE, 08:00, 12:00, 13:00, 17:00, 240, 480, COMPLETED",
            "LEAVE, 13:00, 17:00, 08:00, 12:00, 240, 480, COMPLETED",
            "LEAVE, 09:00, 10:00, 08:00, 17:00, 60, 480, COMPLETED",
            "LATE_EARLY, 08:00, 09:00, -, 17:00, 60, 60, INCOMPLETE" })
    void creditsApprovedAbsenceWithoutChangingPunchSchedules(FormType type, String start, String end, String entry,
            String exit, short credited, int total, String status) {
        approveTimeCredits(approvedRequest(type, start, end));
        assertEquals(credited, savedDay().getWorkedMinutes());
        assertEquals("PENDING", savedDay().getStatus());
        if (!"-".equals(entry)) {
            assertEquals("IN_PROGRESS", punchAt(entry).status());
        }
        var result = punchAt(exit);
        assertEquals(List.of("08:00", "17:00"), scheduledTimes(result));
        assertEquals(total, result.workedMinutes());
        assertEquals(status, result.status());
    }

    @Test
    void creditsAbsenceApprovedAfterTheDayIsPunched() {
        punchAt("08:30");
        assertEquals(450, punchAt("17:00").workedMinutes());
        approveTimeCredits(approvedRequest(FormType.LATE_EARLY, "08:00", "08:30"));
        assertEquals((short) 480, savedDay().getWorkedMinutes());
        assertEquals("COMPLETED", savedDay().getStatus());
        assertEquals("LATE", service.getUserAttendanceByDate(id, date).schedules().getFirst().status());
    }

    @Test
    void approvedLateArrivalStillCloses() {
        approveTimeCredits(approvedRequest(FormType.LATE_EARLY, "08:00", "09:00"));
        assertThrows(InvalidWorkScheduleException.class, () -> punchAt("09:30:01"));
    }

    @Test
    void twoHalfDaysOfLeaveCompleteTheDay() {
        approveTimeCredits(approvedRequest(FormType.LEAVE, "08:00", "12:00"), approvedRequest(FormType.LEAVE, "13:00", "17:00"));
        assertEquals((short) 480, savedDay().getWorkedMinutes());
        assertEquals("COMPLETED", savedDay().getStatus());
        assertThrows(InvalidWorkScheduleException.class, () -> punchAt("17:00"));
    }

    @Test
    void fieldMorningLeaveOnlyNeedsTheAfternoonPair() {
        user.setDefaultWorkMode("FIELD");
        approveTimeCredits(approvedRequest(FormType.LEAVE, "08:00", "12:00"));
        var slots = service.getUserAttendanceByDate(id, date).schedules();
        assertEquals(4, slots.size());
        assertNull(slots.get(0).expectedTime());
        assertNull(slots.get(1).expectedTime());
        assertThrows(InvalidWorkScheduleException.class, () -> punchFieldAt("08:00"));
        punchFieldAt("13:00");
        var result = punchFieldAt("17:00");
        assertEquals(480, result.workedMinutes());
        assertEquals("COMPLETED", result.status());
    }

    @Test
    void fullLeaveBlocksPunching() {
        service.applyApprovedRequest(approvedRequest(FormType.LEAVE, "08:00", "17:00"));
        assertEquals("LEAVE", savedDay().getStatus());
        assertEquals((short) 480, savedDay().getWorkedMinutes());
        assertThrows(LeaveDayException.class, () -> service.getUserAttendanceByDate(id, date));
        assertThrows(LeaveDayException.class, () -> punchAt("08:00"));
    }

    @ParameterizedTest
    @CsvSource({ "0, 0", "240, 240", "480, 480" })
    void fullLeaveCreditsOnlyPaidTime(int paid, short worked) {
        when(requestLimitService.getPaidMinutes(any(), any())).thenReturn(paid);
        approveTimeCredits(approvedRequest(FormType.LEAVE, "08:00", "17:00"));
        assertEquals("LEAVE", savedDay().getStatus());
        assertEquals(worked, savedDay().getWorkedMinutes());
    }

    @Test
    void unpaidMorningLeaveExcusesPunchesWithoutCredit() {
        when(requestLimitService.getPaidMinutes(any(), any())).thenReturn(60);
        approveTimeCredits(approvedRequest(FormType.LEAVE, "08:00", "12:00"));
        punchAt("13:00");
        var result = punchAt("17:00");
        assertEquals(300, result.workedMinutes());
        assertEquals("INCOMPLETE", result.status());
    }

    @Test
    void adjustmentCreditsWorkedTimeWithoutPunches() {
        approveTimeCredits(approvedRequest(FormType.ATTENDANCE_ADJUSTMENT, "08:00", "17:00"));
        var result = service.getUserAttendanceByDate(id, date);
        assertEquals(480, result.workedMinutes());
        assertEquals("COMPLETED", result.status());
    }

    @Test
    void adjustmentAddsToRecordedTimeAndCountsOverlapsOnce() {
        punchAt("08:30");
        assertEquals(450, punchAt("17:00").workedMinutes());
        approveTimeCredits(approvedRequest(FormType.ATTENDANCE_ADJUSTMENT, "08:00", "10:00"));
        assertEquals((short) 480, savedDay().getWorkedMinutes());
        assertEquals("COMPLETED", savedDay().getStatus());
    }

    @Test
    void partialAdjustmentCreditsOnlyTheRequestedTime() {
        approveTimeCredits(approvedRequest(FormType.ATTENDANCE_ADJUSTMENT, "11:00", "15:00"));
        assertEquals((short) 180, savedDay().getWorkedMinutes());
        assertEquals("INCOMPLETE", savedDay().getStatus());
    }

    @Test
    void adjustmentForForgottenFieldAfternoonKeepsTheMorning() {
        user.setDefaultWorkMode("FIELD");
        punchFieldAt("08:00");
        punchFieldAt("12:00");
        approveTimeCredits(approvedRequest(FormType.ATTENDANCE_ADJUSTMENT, "13:00", "17:00"));
        assertEquals((short) 480, savedDay().getWorkedMinutes());
        assertEquals("COMPLETED", savedDay().getStatus());
    }

    @Test
    void adjustmentForMissedFieldEntryKeepsTheAfternoon() {
        user.setDefaultWorkMode("FIELD");
        approveTimeCredits(approvedRequest(FormType.ATTENDANCE_ADJUSTMENT, "08:00", "12:00"));
        punchFieldAt("13:00");
        var result = punchFieldAt("17:00");
        assertEquals(480, result.workedMinutes());
        assertEquals("COMPLETED", result.status());
    }

    @Test
    void keepsAdjustedTimeWhenOnlyCheckoutIsPunched() {
        approveTimeCredits(approvedRequest(FormType.ATTENDANCE_ADJUSTMENT, "08:00", "17:00"));
        var result = punchAt("17:00");
        assertEquals("MISSED", result.schedules().getFirst().status());
        assertEquals(480, result.workedMinutes());
        assertEquals("COMPLETED", result.status());
    }

    @Test
    void keepsAdjustedTimeWhenLaterPunchesCoverLess() {
        approveTimeCredits(approvedRequest(FormType.ATTENDANCE_ADJUSTMENT, "08:00", "17:00"));
        assertEquals("COMPLETED", punchAt("08:30").status());
        var result = punchAt("17:00");
        assertEquals(480, result.workedMinutes());
        assertEquals("COMPLETED", result.status());
    }

    @Test
    void countsFieldMorningWhenAfternoonLeaveIsApprovedLater() {
        user.setDefaultWorkMode("FIELD");
        punchFieldAt("08:00");
        punchFieldAt("12:00");
        approveTimeCredits(approvedRequest(FormType.LEAVE, "13:00", "17:00"));
        var workDay = workDayRepository.findByUserIdAndWorkDate(id, date).orElseThrow();
        assertEquals((short) 480, workDay.getWorkedMinutes());
        assertEquals("COMPLETED", workDay.getStatus());
    }

    @Test
    void plansTwoFieldPunchesWhenTheShiftHasNoBreak() {
        user.getDefaultShift().setBreakStartTime(null);
        user.getDefaultShift().setBreakEndTime(null);
        var request = approvedRequest(FormType.FIELD, "08:00", "17:00");
        request.setProject(user.getDefaultProject());
        request.setShift(user.getDefaultShift());
        service.applyApprovedRequest(request);
        assertEquals(List.of("08:00", "17:00"), scheduledTimes(service.getUserAttendanceByDate(id, date)));
        punchFieldAt("08:00");
        assertEquals(540, punchFieldAt("17:00").workedMinutes());
    }

    @Test
    void creditsOvertimeOnApprovalAndRecordsItWithPhotos() {
        service.applyApprovedRequest(approvedRequest(FormType.OVERTIME, "17:30", "19:30"));
        assertEquals((short) 120, savedDay().getOtMinutes());
        punchAt("08:00");
        // The forgotten regular checkout comes before overtime.
        assertEquals("COMPLETED", punchAt("17:30").status());
        assertThrows(InvalidImageException.class, () -> punchAt("17:31"));
        punchFieldAt("17:31");
        var result = punchFieldAt("19:40");
        assertEquals(List.of("08:00", "17:00", "17:30", "19:30"), scheduledTimes(result));
        assertEquals(List.of("LATE", "DEDICATED"), result.schedules().subList(2, 4).stream()
                .map(AttendanceResponse.ScheduleResponse::status).toList());
        assertEquals(LocalTime.of(17, 0), result.end());
        assertEquals(480, result.workedMinutes());
        assertEquals((short) 120, savedDay().getOtMinutes());
    }

    @Test
    void recordsOvertimeOnTheEveningOfADayOfLeave() {
        var leave = approvedRequest(FormType.LEAVE, "08:00", "17:00");
        // Leave over several days also spans the evening.
        leave.setEndAt(leave.getEndAt().plusDays(1));
        approveTimeCredits(leave, approvedRequest(FormType.OVERTIME, "18:00", "20:00"));
        punchFieldAt("18:00");
        var result = punchFieldAt("20:00");
        assertEquals(List.of("18:00", "20:00"), scheduledTimes(result));
        assertEquals("LEAVE", result.status());
        assertEquals(480, result.workedMinutes());
        assertEquals((short) 120, savedDay().getOtMinutes());
    }

    @Test
    void recordsOvertimeOnDaysOff() {
        user.getDefaultShift().setWorkingDays(List.of(date.plusDays(1).getDayOfWeek().getValue()));
        var request = approvedRequest(FormType.OVERTIME, "08:00", "10:00");
        var site = new Project();
        site.setId(UUID.randomUUID());
        site.setName("Thủ Đức");
        request.setProject(site);
        when(shiftService.getFirstShift(site.getId())).thenReturn(user.getDefaultShift());
        when(requestRepository.findApprovedOvertimeProjects(any(), any(), any())).thenReturn(List.of(site));
        service.applyApprovedRequest(request);
        assertEquals(site, savedDay().getProject());
        assertEquals("IN_PROGRESS", punchFieldAt("08:00").status());
        var result = punchFieldAt("10:00");
        verify(storage, times(2)).uploadImage(any(), org.mockito.ArgumentMatchers.endsWith("_TC_ThuDuc"));
        assertEquals("OVERTIME", result.workMode());
        assertEquals("COMPLETED", result.status());
        assertEquals(0, result.workedMinutes());
        assertEquals((short) 120, savedDay().getOtMinutes());
    }

    private AttendanceResponse punchFieldAt(String time) {
        var now = date.atTime(LocalTime.parse(time)).atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toOffsetDateTime();
        return service.recordAttendanceAt(user, point, new MockMultipartFile("file", new byte[]{1}), now);
    }

    @Test
    void daysOffAndExemptUsersDoNotGetSchedules() {
        user.getDefaultShift().setWorkingDays(List.of(date.plusDays(1).getDayOfWeek().getValue()));
        service.applyApprovedRequest(approvedRequest(FormType.LEAVE, "08:00", "17:00"));
        user.setIsAttendanceRequired(false);
        service.applyApprovedRequest(approvedRequest(FormType.OVERTIME, "18:00", "20:00"));
        assertThrows(InvalidWorkScheduleException.class, () -> service.recordAttendance(id, point, null));
        verify(workDayRepository, never()).save(any());
    }
}
