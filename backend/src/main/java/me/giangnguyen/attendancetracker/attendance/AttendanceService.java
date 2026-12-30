package me.giangnguyen.attendancetracker.attendance;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.attendance.day.WorkDay;
import me.giangnguyen.attendancetracker.attendance.day.WorkDayRepository;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceMonthResponse;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceMonthSummaryResponse;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceRequest;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceSettingsResponse;
import me.giangnguyen.attendancetracker.attendance.dto.UpdateAttendanceSettingsRequest;
import me.giangnguyen.attendancetracker.attendance.setting.AttendanceSettings;
import me.giangnguyen.attendancetracker.attendance.setting.AttendanceSettingsRepository;
import me.giangnguyen.attendancetracker.attendance.type.MonthAttendanceCount;
import me.giangnguyen.attendancetracker.attendance.type.AttendanceMonthRow;
import me.giangnguyen.attendancetracker.attendance.type.AttendancePlan;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceResponse;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceMonthTotalsResponse;
import me.giangnguyen.attendancetracker.attendance.exception.AttendanceDayNotFoundException;
import me.giangnguyen.attendancetracker.attendance.exception.InvalidAttendancePeriodException;
import me.giangnguyen.attendancetracker.attendance.exception.InvalidWorkScheduleException;
import me.giangnguyen.attendancetracker.attendance.exception.LeaveDayException;
import me.giangnguyen.attendancetracker.attendance.exception.NonWorkingDayException;
import me.giangnguyen.attendancetracker.attendance.schedule.WorkSchedule;
import me.giangnguyen.attendancetracker.attendance.schedule.WorkScheduleRepository;
import me.giangnguyen.attendancetracker.audit.AuditService;
import me.giangnguyen.attendancetracker.audit.type.AuditAction;
import me.giangnguyen.attendancetracker.common.exception.InvalidImageException;
import me.giangnguyen.attendancetracker.common.type.StoredFileMonth;
import me.giangnguyen.attendancetracker.common.util.ImageStorageUtil;
import me.giangnguyen.attendancetracker.consent.ConsentService;
import me.giangnguyen.attendancetracker.form.type.FormType;
import me.giangnguyen.attendancetracker.project.Project;
import me.giangnguyen.attendancetracker.project.shift.Shift;
import me.giangnguyen.attendancetracker.project.shift.ShiftService;
import me.giangnguyen.attendancetracker.request.Request;
import me.giangnguyen.attendancetracker.request.RequestDuration;
import me.giangnguyen.attendancetracker.request.RequestRepository;
import me.giangnguyen.attendancetracker.request.limit.RequestLimitService;
import me.giangnguyen.attendancetracker.user.User;
import me.giangnguyen.attendancetracker.user.UserService;

@Service
@RequiredArgsConstructor
public class AttendanceService {
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private final WorkDayRepository workDayRepository;
    private final WorkScheduleRepository workScheduleRepository;
    private final AttendanceEventRepository attendanceEventRepository;
    private final RequestRepository requestRepository;
    private final RequestLimitService requestLimitService;
    private final ShiftService shiftService;
    private final UserService userService;
    private final ConsentService consentService;
    private final ImageStorageUtil imageStorage;
    private final AttendanceSettingsRepository attendanceSettingsRepository;
    private final AuditService auditService;

    @Value("${app.attendance.required-working-minutes}")
    private int requiredWorkingMinutes;

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('MANAGER')")
    public AttendanceMonthTotalsResponse getAllUsersAttendanceByMonth(
            YearMonth month, List<LocalDate> dates, LocalDate from, LocalDate to, UUID projectId, UUID userId) {
        var selectedDates = resolveAttendanceDates(month, dates, from, to);
        var start = month.atDay(1);
        var end = month.atEndOfMonth();
        var projects = workDayRepository.findAttendanceProjectsByMonth(start, end);
        var days = workDayRepository.findWorkDaysForAllUsersByMonth(start, end).stream()
                .collect(Collectors.groupingBy(day -> day.getUser().getId()));
        var schedules = workScheduleRepository.findOvertimeSchedulesForAllUsersByMonth(start, end).stream()
                .collect(Collectors.groupingBy(slot -> slot.getWorkDay().getId()));

        var users = new ArrayList<AttendanceMonthTotalsResponse.UserOption>();
        var totals = new ArrayList<AttendanceMonthTotalsResponse.Total>();
        for (var user : workDayRepository.findAttendanceUsersByMonth(start, end)) {
            boolean hasMonthlyHours = false;
            boolean hasSelectedHours = false;
            int workDays = 0;
            int overtimeSeconds = 0;
            for (var day : days.getOrDefault(user.id(), List.of())) {
                var slots = schedules.getOrDefault(day.getId(), List.of());
                int extraSeconds = overtimeSeconds(day, slots);
                if (day.getWorkedMinutes() == 0 && extraSeconds == 0) continue;

                // Keep month-wide filter options independent of the selected chart rows.
                hasMonthlyHours = true;
                if (userId != null && !user.id().equals(userId)) continue;
                if (projectId != null && !day.getProject().getId().equals(projectId)) continue;
                if (!selectedDates.contains(day.getWorkDate())) continue;

                hasSelectedHours = true;
                if (meetsRequiredMinutes(day)) workDays++;
                overtimeSeconds += extraSeconds;
            }
            if (hasMonthlyHours) users.add(user);
            if (hasSelectedHours) {
                totals.add(new AttendanceMonthTotalsResponse.Total(user.id(), workDays, secondsToHours(overtimeSeconds)));
            }
        }
        return new AttendanceMonthTotalsResponse(projects, users, totals);
    }

    /** Builds the accountant's Excel timesheet, which marks each day and leaves the totals empty. */
    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('MANAGER')")
    public byte[] exportAllUsersAttendanceByMonth(YearMonth month) {
        var start = month.atDay(1);
        var end = month.atEndOfMonth();
        var daysByUser = workDayRepository.findWorkDaysForAllUsersByMonth(start, end).stream()
                .collect(Collectors.groupingBy(day -> day.getUser().getId(),
                        Collectors.toMap(WorkDay::getWorkDate, day -> day)));
        var schedules = workScheduleRepository.findSchedulesForAllUsersByMonth(start, end).stream()
                .collect(Collectors.groupingBy(slot -> slot.getWorkDay().getId()));

        var rows = new ArrayList<AttendanceMonthRow>();
        for (var user : userService.getUsersWithRequiredAttendanceSince(
                start.atStartOfDay(ZONE).toOffsetDateTime())) {
            var days = daysByUser.getOrDefault(user.getId(), Map.of());
            var marks = start.datesUntil(end.plusDays(1)).map(date -> {
                var day = days.get(date);
                return day == null ? "" : markWorkDay(day, schedules.getOrDefault(day.getId(), List.of()));
            }).toList();
            rows.add(new AttendanceMonthRow(user.getFullName(), user.getPosition().getName(), marks));
        }
        return AttendanceMonthWorkbook.write(month, rows);
    }

    @Transactional(readOnly = true)
    // Punches call this method directly, so they always read the database.
    @Cacheable("attendanceSettings")
    public AttendanceSettingsResponse getSettings() {
        return toSettingsResponse(attendanceSettingsRepository.findSettings().orElseThrow());
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public AttendanceSettingsResponse updateSettings(User admin, UpdateAttendanceSettingsRequest request) {
        AttendanceSettings settings = attendanceSettingsRepository.findSettingsForUpdate().orElseThrow();
        AttendanceSettingsResponse oldSettings = toSettingsResponse(settings);

        settings.setOfficeRadiusMeters(request.officeRadiusMeters());
        settings.setGraceWindowMinutes(request.graceWindowMinutes().shortValue());
        settings.setPunchWindowMinutes(request.punchWindowMinutes().shortValue());

        AttendanceSettingsResponse newSettings = toSettingsResponse(settings);
        if (!newSettings.equals(oldSettings)) {
            auditService.recordChange(admin, AuditAction.SETTINGS_UPDATED, null, "attendance",
                    settingsAuditValues(oldSettings), settingsAuditValues(newSettings));
        }
        return newSettings;
    }

    private AttendanceSettingsResponse toSettingsResponse(AttendanceSettings settings) {
        return new AttendanceSettingsResponse(settings.getOfficeRadiusMeters(), settings.getGraceWindowMinutes(),
                settings.getPunchWindowMinutes());
    }

    private Map<String, String> settingsAuditValues(AttendanceSettingsResponse settings) {
        return Map.of(
                "officeRadiusMeters", String.valueOf(settings.officeRadiusMeters()),
                "graceWindowMinutes", String.valueOf(settings.graceWindowMinutes()),
                "punchWindowMinutes", String.valueOf(settings.punchWindowMinutes()));
    }

    /** Counts what deleteAttendanceByMonth would delete. */
    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public MonthAttendanceCount countAttendanceByMonth(YearMonth month) {
        return workDayRepository.countAttendanceInPeriod(month.atDay(1), month.atEndOfMonth());
    }

    /** Deletes the month for every user and returns the keys of the punch photos. */
    @Transactional(propagation = Propagation.MANDATORY)
    @PreAuthorize("hasRole('ADMIN')")
    public List<String> deleteAttendanceByMonth(YearMonth month) {
        var start = month.atDay(1);
        var end = month.atEndOfMonth();
        var photoKeys = attendanceEventRepository.findPhotoKeysInPeriod(start, end);

        attendanceEventRepository.deleteEventsInPeriod(start, end);
        workScheduleRepository.deleteSchedulesInPeriod(start, end);
        workDayRepository.deleteWorkDaysInPeriod(start, end);
        return photoKeys;
    }

    /** Maps every punch photo key to the month of its work day. */
    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, YearMonth> getMonthsByPhotoKey() {
        return attendanceEventRepository.findPhotoMonths().stream()
                .collect(Collectors.toMap(StoredFileMonth::objectKey, file -> YearMonth.parse(file.month()),
                        (first, second) -> first));
    }

    private String markWorkDay(WorkDay day, List<WorkSchedule> slots) {
        var plan = new AttendancePlan(day, slots);
        var regular = regularSchedules(plan);
        String mark = "";
        if ("LEAVE".equals(day.getStatus())) {
            mark = meetsRequiredMinutes(day) ? "HL" : "KL";
        } else if (!regular.isEmpty() && meetsRequiredMinutes(day)) {
            mark = switch (regular.getFirst().getWorkMode()) {
                case "BUSINESS_TRIP" -> "C";
                case "FIELD" -> "N";
                default -> "V";
            };
        }

        int overtimeSeconds = overtimeSeconds(day, overtimeSchedules(plan));
        if (overtimeSeconds == 0) return mark;

        String overtime = secondsToHours(overtimeSeconds).setScale(2, RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString() + "H";
        return mark.isEmpty() ? overtime : mark + "+" + overtime;
    }

    private int overtimeSeconds(WorkDay day, List<WorkSchedule> overtimeSlots) {
        return day.getOtMinutes() > 0 ? day.getOtMinutes() * 60
                : recordedSeconds(day.getWorkDate(), overtimeSlots).cardinality();
    }

    private List<LocalDate> resolveAttendanceDates(YearMonth month, List<LocalDate> dates, LocalDate from, LocalDate to) {
        if (dates != null) {
            if (dates.isEmpty() || from != null || to != null
                    || dates.stream().anyMatch(date -> date == null || !YearMonth.from(date).equals(month))) {
                throw new InvalidAttendancePeriodException();
            }
            return dates.stream().distinct().toList();
        }
        if (from == null && to == null) {
            return month.atDay(1).datesUntil(month.atEndOfMonth().plusDays(1)).toList();
        }
        if (from == null || to == null || from.isAfter(to)
                || !YearMonth.from(from).equals(month) || !YearMonth.from(to).equals(month)) {
            throw new InvalidAttendancePeriodException();
        }
        return from.datesUntil(to.plusDays(1)).toList();
    }

    private BigDecimal secondsToHours(int seconds) {
        return BigDecimal.valueOf(seconds).divide(BigDecimal.valueOf(3600), 6, RoundingMode.HALF_UP);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("isAuthenticated() and #userId == principal")
    public AttendanceMonthResponse getUserAttendanceByMonth(UUID userId, YearMonth month) {
        User user = userService.getActiveUser(userId);
        var days = workDayRepository.findAttendanceDays(user.getId(), month.atDay(1), month.atEndOfMonth());
        return new AttendanceMonthResponse(days);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("isAuthenticated() and #userId == principal")
    public AttendanceMonthSummaryResponse getUserAttendanceSummaryByMonth(UUID userId, YearMonth month) {
        requireAttendance(userService.getActiveUser(userId));
        var start = month.atDay(1);
        var end = month.atEndOfMonth();
        var days = workDayRepository.findByUserIdAndWorkDateBetween(userId, start, end).stream()
                .collect(Collectors.toMap(WorkDay::getWorkDate, day -> day));
        var schedules = workScheduleRepository.findMonthlySchedules(userId, start, end).stream()
                .collect(Collectors.groupingBy(slot -> slot.getWorkDay().getWorkDate()));

        int completedDays = 0;
        int incompleteDays = 0;
        int leaveDays = 0;
        for (var day : days.values()) {
            switch (day.getStatus()) {
                case "COMPLETED" -> {
                    // Overtime on a day off is not a regular workday.
                    if (day.getWorkedMinutes() > 0 || day.getOtMinutes() == 0) completedDays++;
                }
                case "INCOMPLETE" -> incompleteDays++;
                case "LEAVE" -> leaveDays++;
            }
        }

        var summaries = start.datesUntil(end.plusDays(1))
                .map(date -> summarizeDay(date, days.get(date), schedules.getOrDefault(date, List.of())))
                .toList();
        return new AttendanceMonthSummaryResponse(completedDays, incompleteDays, leaveDays, summaries);
    }

    // Each bit represents one local second. Remove overlaps before stacking the durations.
    private AttendanceMonthSummaryResponse.Day summarizeDay(LocalDate date, WorkDay day, List<WorkSchedule> slots) {
        if (day == null || "LEAVE".equals(day.getStatus()) && day.getOtMinutes() == 0) {
            return new AttendanceMonthSummaryResponse.Day(date, day == null ? null : day.getStatus(),
                    null, null, null, List.of());
        }

        var regular = slots.stream().filter(s -> !"OVERTIME".equals(s.getWorkMode())).toList();
        var extra = slots.stream().filter(s -> "OVERTIME".equals(s.getWorkMode())).toList();
        var overtime = recordedSeconds(date, extra);
        if (day.getOtMinutes() > 0 && !extra.isEmpty()) {
            // The approved hours are the total, so punches outside them do not count.
            overtime.and(interval(second(date, extra.getFirst().getScheduledTime()),
                    second(date, extra.getLast().getScheduledTime())));
        }
        var worked = recordedSeconds(date, regular);
        boolean hasRecordedWork = !worked.isEmpty();
        var earlyArrival = new BitSet();
        var lateArrival = new BitSet();
        var earlyDeparture = new BitSet();
        var afterShift = new BitSet();
        Integer dedicatedStart = null;
        String checkInStatus = null;
        String checkOutStatus = null;
        var lunch = new BitSet();
        String mode = extra.isEmpty() ? null : "OVERTIME";

        if (!regular.isEmpty()) {
            var first = regular.getFirst();
            var last = regular.getLast();
            mode = first.getWorkMode();
            checkInStatus = "CHECK_IN".equals(first.getEventType()) ? first.getStatus() : null;
            checkOutStatus = "CHECK_OUT".equals(last.getEventType()) ? last.getStatus() : null;
            int start = second(date, first.getScheduledTime());
            int end = second(date, last.getScheduledTime());
            if ("CHECK_IN".equals(first.getEventType()) && first.getEvent() != null) {
                int arrival = second(date, first.getEvent().getEventTime());
                earlyArrival = interval(arrival, start);
                lateArrival = interval(start, Math.min(arrival, end));
            }
            if ("CHECK_OUT".equals(last.getEventType()) && last.getEvent() != null) {
                int departure = second(date, last.getEvent().getEventTime());
                earlyDeparture = interval(Math.max(start, departure), end);
                afterShift = interval(end, departure);
                if ("DEDICATED".equals(checkOutStatus)) {
                    dedicatedStart = end;
                }
            }
            worked.and(interval(start, end));
            var shift = day.getShift();
            if (shift.getBreakStartTime() != null && shift.getBreakEndTime() != null) {
                var plannedBreak = interval(shift.getBreakStartTime().toSecondOfDay(),
                        shift.getBreakEndTime().toSecondOfDay());
                lateArrival.andNot(plannedBreak);
                earlyDeparture.andNot(plannedBreak);
                lunch.or(plannedBreak);
                lunch.and(worked);
            }
            // Field staff punch out and back in for lunch.
            if (regular.size() >= 3 && "CHECK_OUT".equals(regular.get(1).getEventType())
                    && "CHECK_IN".equals(regular.get(2).getEventType())
                    && regular.get(1).getEvent() != null && regular.get(2).getEvent() != null) {
                lunch = interval(second(date, regular.get(1).getEvent().getEventTime()),
                        second(date, regular.get(2).getEvent().getEventTime()));
            }
        }

        for (var segment : List.of(earlyArrival, lateArrival, worked, lunch, earlyDeparture, afterShift)) {
            segment.andNot(overtime);
        }
        worked.andNot(lunch);
        var ranges = new ArrayList<AttendanceMonthSummaryResponse.TimeRange>();
        addTimeRanges(ranges, "earlyArrivalHours", earlyArrival);
        addTimeRanges(ranges, "lateArrivalHours", lateArrival);
        addTimeRanges(ranges, "regularHours", worked);
        addTimeRanges(ranges, "breakHours", lunch);
        addTimeRanges(ranges, "earlyDepartureHours", earlyDeparture);
        // Use the saved grade even if the configured punch window changes later.
        if (dedicatedStart != null && afterShift.isEmpty()) {
            // A checkout at shift end has a grade even when there are no extra seconds.
            ranges.add(new AttendanceMonthSummaryResponse.TimeRange("dedicatedHours", dedicatedStart, 0));
        } else {
            addTimeRanges(ranges, dedicatedStart == null ? "lateDepartureHours" : "dedicatedHours", afterShift);
        }
        addTimeRanges(ranges, "overtimeHours", overtime);

        // An approved attendance correction may adjust regular or overtime totals without adding punches (attendance event records).
        // Use the stored duration and leave the start time null when no punch pair is available.
        // Used for updating attendance function
        if (!hasRecordedWork && "COMPLETED".equals(day.getStatus()) && day.getWorkedMinutes() > 0) {
            ranges.add(new AttendanceMonthSummaryResponse.TimeRange("regularHours", null, day.getWorkedMinutes() * 60));
        }
        int unpunchedOvertime = day.getOtMinutes() * 60 - overtime.cardinality();
        if (day.getOtMinutes() > 0 && unpunchedOvertime > 0) {
            ranges.add(new AttendanceMonthSummaryResponse.TimeRange("overtimeHours", null, unpunchedOvertime));
        }
        return new AttendanceMonthSummaryResponse.Day(date, day.getStatus(), mode,
                checkInStatus, checkOutStatus, ranges);
    }

    private void addTimeRanges(List<AttendanceMonthSummaryResponse.TimeRange> ranges,
                               String category, BitSet seconds) {
        int start = seconds.nextSetBit(0);
        while (start >= 0) {
            int end = seconds.nextClearBit(start);
            ranges.add(new AttendanceMonthSummaryResponse.TimeRange(category, start, end - start));
            start = seconds.nextSetBit(end);
        }
    }

    // Pair adjacent planned punches only, so a missing checkout never spans the next shift.
    private BitSet recordedSeconds(LocalDate date, List<WorkSchedule> slots) {
        var seconds = new BitSet();
        for (int i = 1; i < slots.size(); i++) {
            var in = slots.get(i - 1);
            var out = slots.get(i);
            if ("CHECK_IN".equals(in.getEventType()) && "CHECK_OUT".equals(out.getEventType())
                    && in.getEvent() != null && out.getEvent() != null) {
                seconds.or(interval(second(date, in.getEvent().getEventTime()),
                        second(date, out.getEvent().getEventTime())));
            }
        }
        return seconds;
    }

    // Prevent negative seconds for early arrivals and late departures, and clamp to 86,400 seconds in a day.
    private int second(LocalDate date, OffsetDateTime time) {
        long elapsed = Duration.between(date.atStartOfDay(ZONE).toInstant(), time.toInstant()).toSeconds();
        return (int) Math.clamp(elapsed, 0, 86_400);
    }

    private BitSet interval(int start, int end) {
        var seconds = new BitSet();
        if (end > start) seconds.set(start, end);
        return seconds;
    }

    @Transactional
    @PreAuthorize("isAuthenticated()")
    public AttendanceResponse getUserAttendanceByDate(UUID userId, LocalDate date) {
        if (date.equals(LocalDate.now(ZONE))) {
            User user = userService.lockActiveUser(userId);
            requireAttendance(user);
            return toAttendanceResponse(getOrCreateAttendancePlan(user, date));
        }

        requireAttendance(userService.getActiveUser(userId));
        return toAttendanceResponse(workDayRepository.findByUserIdAndWorkDate(userId, date)
                .map(this::loadAttendancePlan).orElseThrow(AttendanceDayNotFoundException::new));
    }

    @Transactional
    @PreAuthorize("isAuthenticated()")
    public AttendanceResponse recordAttendance(UUID userId, AttendanceRequest request, MultipartFile file) {
        User user = userService.lockActiveUser(userId);
        requireAttendance(user);
        consentService.requireLocationPhotoConsent(userId);
        return recordAttendanceAt(user, request, file, OffsetDateTime.now(ZONE));
    }

    AttendanceResponse recordAttendanceAt(User user, AttendanceRequest request,
            MultipartFile file, OffsetDateTime punchTime) {
        var plan = getOrCreateAttendancePlan(user, punchTime.toLocalDate());
        var absences = findApprovedAbsences(plan.workDay());
        var regular = requiredSchedules(regularSchedules(plan), absences);
        var currentSchedule = resolveCurrentSchedule(plan, regular, absences, punchTime);
        if (!isWaiting(currentSchedule)) {
            throw new InvalidWorkScheduleException();
        }

        var event = new AttendanceEvent();
        event.setWorkSchedule(currentSchedule);
        event.setEventTime(punchTime);
        event.setLatitude(request.latitude());
        event.setLongitude(request.longitude());
        if (!"OFFICE".equals(currentSchedule.getWorkMode())) {
            event.setPhotoUrl(uploadPunchPhoto(file, user, currentSchedule));
        }
        currentSchedule.setEvent(attendanceEventRepository.save(event));

        currentSchedule.setStatus(determinePunchStatus(currentSchedule, punchTime));
        // Overtime minutes were credited on approval. These punches only confirm them.
        if (!"OVERTIME".equals(currentSchedule.getWorkMode())) {
            updateWorkDayAfterPunch(plan.workDay(), regular);
        } else if (regularSchedules(plan).isEmpty() && !"LEAVE".equals(plan.workDay().getStatus())) {
            // Nothing else settles a day off that only has overtime.
            var overtime = overtimeSchedules(plan);
            boolean isFinished = overtime.getLast().getEvent() != null;
            boolean isComplete = overtime.stream().allMatch(slot -> slot.getEvent() != null);
            plan.workDay().setStatus(isComplete ? "COMPLETED" : isFinished ? "INCOMPLETE" : "IN_PROGRESS");
        }
        return toAttendanceResponse(plan);
    }

    // Regular punches come first. Overtime is offered once no regular punch is open.
    private WorkSchedule resolveCurrentSchedule(AttendancePlan plan, List<WorkSchedule> regular,
            List<Request> absences, OffsetDateTime now) {
        // The saved plan includes approved changes to the user's default work mode.
        var current = regular.isEmpty() ? null : switch (regular.getFirst().getWorkMode()) {
            case "OFFICE" -> resolveOfficeSchedule(regular, absences, now);
            case "FIELD" -> resolveFieldSchedule(regular, absences, now);
            case "BUSINESS_TRIP" -> resolveBusinessTripSchedule(regular, absences, now);
            default -> throw new InvalidWorkScheduleException();
        };
        var overtime = overtimeSchedules(plan);
        if (isWaiting(current) || overtime.size() != 2) {
            return current;
        }
        // Leave on the same day does not move overtime.
        return resolvePhotoSchedule(overtime.getFirst(), overtime.getLast(), List.of(), now);
    }

    private boolean isWaiting(WorkSchedule schedule) {
        return schedule != null && "WAITING".equals(schedule.getStatus()) && schedule.getEvent() == null;
    }

    private String uploadPunchPhoto(MultipartFile file, User user, WorkSchedule schedule) {
        if (file == null || file.isEmpty()) {
            throw new InvalidImageException("A photo is required for this attendance mode.");
        }

        var workDay = schedule.getWorkDay();
        var project = workDay.getProject();
        if ("OVERTIME".equals(schedule.getWorkMode())) {
            var start = workDay.getWorkDate().atStartOfDay(ZONE).toOffsetDateTime();
            project = requestRepository.findApprovedOvertimeProjects(user.getId(), start, start.plusDays(1))
                    .stream().findFirst().orElse(project);
        }
        boolean isTrip = "BUSINESS_TRIP".equals(schedule.getWorkMode());
        String mode = isTrip ? "CT" : "FIELD".equals(schedule.getWorkMode()) ? "NN" : "TC";
        // Examples: NguyenVanA_20261130_CT_BinhDuong and NguyenVanA_20261130_NN_BenCat
        return imageStorage.uploadImage(file, ImageStorageUtil.buildFileName(user.getFullName(),
                workDay.getWorkDate().format(DateTimeFormatter.BASIC_ISO_DATE), mode,
                isTrip ? provinceOf(project.getLocation()) : project.getName()));
    }

    // "Gò Vấp, Thành phố Hồ Chí Minh" becomes "Hồ Chí Minh".
    private String provinceOf(String location) {
        return location.substring(location.lastIndexOf(',') + 1).strip()
                .replaceFirst("(?iu)^(thành phố|tỉnh|tp\\.?)\\s+", "");
    }

    private void requireAttendance(User user) {
        if (!Boolean.TRUE.equals(user.getIsAttendanceRequired())) {
            throw new InvalidWorkScheduleException();
        }
    }

    private AttendancePlan getOrCreateAttendancePlan(User user, LocalDate date) {
        return workDayRepository.findByUserIdAndWorkDate(user.getId(), date)
                .map(this::loadAttendancePlan).orElseGet(() -> createAttendancePlan(user, date));
    }

    private AttendancePlan loadAttendancePlan(WorkDay workDay) {
        var schedules = findActiveSchedules(workDay);
        // A full day of leave cancels the regular schedules, so only overtime can remain.
        if (schedules.isEmpty() && "LEAVE".equals(workDay.getStatus())) {
            throw new LeaveDayException();
        }
        if (schedules.isEmpty()) {
            throw new InvalidWorkScheduleException();
        }
        return new AttendancePlan(workDay, schedules);
    }

    private List<WorkSchedule> findActiveSchedules(WorkDay workDay) {
        return workScheduleRepository
                .findByWorkDayIdAndStatusNotOrderByScheduledTime(workDay.getId(), "CANCELLED");
    }

    // Approved requests already have a saved day, so a new day always uses the user's defaults.
    private AttendancePlan createAttendancePlan(User user, LocalDate date) {
        if (!isWorkingDay(user, date)) {
            throw new NonWorkingDayException();
        }

        var workDay = newWorkDay(user, date, user.getDefaultProject(), user.getDefaultShift());
        var schedules = createRegularSchedules(workDay, user.getDefaultWorkMode());
        workDayRepository.save(workDay);
        workScheduleRepository.saveAll(schedules);
        return new AttendancePlan(workDay, schedules);
    }

    private boolean isWorkingDay(User user, LocalDate date) {
        var defaultShift = user.getDefaultShift();
        return defaultShift == null || defaultShift.getWorkingDays().contains(date.getDayOfWeek().getValue());
    }

    private WorkDay newWorkDay(User user, LocalDate date, Project project, Shift shift) {
        if (project == null || shift == null) {
            throw new InvalidWorkScheduleException();
        }

        var workDay = new WorkDay();
        workDay.setUser(user);
        workDay.setWorkDate(date);
        workDay.setProject(project);
        workDay.setShift(shift);
        workDay.setGraceWindowMinutes((short) getSettings().graceWindowMinutes());
        return workDay;
    }

    private List<WorkSchedule> createRegularSchedules(WorkDay workDay, String workMode) {
        if (workMode == null || !List.of("OFFICE", "FIELD", "BUSINESS_TRIP").contains(workMode)) {
            throw new InvalidWorkScheduleException();
        }

        var shift = workDay.getShift();
        var schedules = new ArrayList<WorkSchedule>();
        schedules.add(createWorkSchedule(workDay, workMode, "CHECK_IN", shift.getStartTime()));

        // Add break schedules for FIELD work mode (4 times a day for attendance tracking)
        if ("FIELD".equals(workMode) && shift.getBreakStartTime() != null && shift.getBreakEndTime() != null) {
            schedules.add(createWorkSchedule(workDay, workMode, "CHECK_OUT", shift.getBreakStartTime()));
            schedules.add(createWorkSchedule(workDay, workMode, "CHECK_IN", shift.getBreakEndTime()));
        }

        schedules.add(createWorkSchedule(workDay, workMode, "CHECK_OUT", shift.getEndTime()));
        return schedules;
    }

    /** Returns the shift planned for this date, including approved assignments and leave. Empty on days off. */
    @Transactional(readOnly = true)
    public Optional<Shift> findPlannedShift(User user, LocalDate date) {
        var workDay = workDayRepository.findByUserIdAndWorkDate(user.getId(), date);
        if (workDay.isEmpty()) {
            return Optional.ofNullable(user.getDefaultShift()).filter(shift -> isWorkingDay(user, date));
        }
        return workDay.filter(day -> "LEAVE".equals(day.getStatus())
                || !regularSchedules(new AttendancePlan(day, findActiveSchedules(day))).isEmpty()).map(WorkDay::getShift);
    }

    /**
     * Writes an approved request into every day it covers. Partial absences, adjustments and overtime only credit work_days.
     * Returns the dates an assignment could not change because the employee had already punched.
     */
    @Transactional
    @PreAuthorize("hasRole('MANAGER')")
    public List<LocalDate> applyApprovedRequest(Request request) {
        var unchangedDates = new ArrayList<LocalDate>();
        User user = userService.lockActiveUser(request.getUser().getId());
        if (!Boolean.TRUE.equals(user.getIsAttendanceRequired())) {
            return unchangedDates;
        }

        FormType type = request.getForm().getType();
        var start = request.getStartAt().atZoneSameInstant(ZONE).toLocalDateTime();
        var end = request.getEndAt().atZoneSameInstant(ZONE).toLocalDateTime();
        // A request ending at midnight does not cover the next day.
        var lastDate = end.minusNanos(1).toLocalDate();
        for (var date = start.toLocalDate(); !date.isAfter(lastDate); date = date.plusDays(1)) {
            var workDay = workDayRepository.findByUserIdAndWorkDate(user.getId(), date).orElse(null);
            boolean isAssignment = type == FormType.FIELD || type == FormType.BUSINESS_TRIP;
            if (workDay == null && !isAssignment) {
                if (isWorkingDay(user, date)) {
                    workDay = createAttendancePlan(user, date).workDay();
                } else if (type == FormType.OVERTIME) {
                    // The day belongs to the overtime project. A shift is required but not used.
                    var project = request.getProject();
                    workDay = workDayRepository.save(
                            newWorkDay(user, date, project, shiftService.getFirstShift(project.getId())));
                } else {
                    continue;
                }
            }

            switch (type) {
                case FIELD, BUSINESS_TRIP -> {
                    if (!assignWorkDay(user, date, workDay, request)) {
                        unchangedDates.add(date);
                    }
                }
                case LEAVE, LATE_EARLY, ATTENDANCE_ADJUSTMENT -> creditApprovedTime(workDay, request);
                case OVERTIME -> {
                    workDay.setOtMinutes((short) (workDay.getOtMinutes() + Duration.between(start, end).toMinutes()));
                    workScheduleRepository.saveAll(List.of(
                            createWorkSchedule(workDay, "OVERTIME", "CHECK_IN", start.toLocalTime()),
                            createWorkSchedule(workDay, "OVERTIME", "CHECK_OUT", end.toLocalTime())));
                }
            }
        }
        return unchangedDates;
    }

    private boolean assignWorkDay(User user, LocalDate date, WorkDay workDay, Request request) {
        if (workDay == null) {
            workDay = workDayRepository.save(newWorkDay(user, date, request.getProject(), request.getShift()));
        } else {
            var regular = regularSchedules(new AttendancePlan(workDay, findActiveSchedules(workDay)));
            if (hasPunches(regular)) {
                return false;
            }
            cancelSchedules(regular);
            workDay.setProject(request.getProject());
            workDay.setShift(request.getShift());
            workDay.setStatus("PENDING");
        }
        workScheduleRepository.saveAll(createRegularSchedules(workDay, request.getForm().getType().name()));
        return true;
    }

    private void creditApprovedTime(WorkDay workDay, Request request) {
        boolean isAdjustment = request.getForm().getType() == FormType.ATTENDANCE_ADJUSTMENT;
        var regular = regularSchedules(new AttendancePlan(workDay, findActiveSchedules(workDay)));
        if (regular.isEmpty()) {
            return;
        }

        if (!isAdjustment && !hasPunches(regular) && !request.getStartAt().isAfter(regular.getFirst().getScheduledTime())
                && !request.getEndAt().isBefore(regular.getLast().getScheduledTime())) {
            cancelSchedules(regular);
            workDay.setStatus("LEAVE");
            // Leave within the form's limit counts as a full working day. Time over the limit is unpaid.
            int paid = paidMinutes(workDay, request);
            var day = workDay.getWorkDate().atStartOfDay();
            long shiftMinutes = RequestDuration.seconds(day, day.plusDays(1), FormType.LEAVE, workDay.getShift()) / 60;
            workDay.setWorkedMinutes((short) (paid > 0 && paid >= shiftMinutes ? requiredWorkingMinutes : paid));
            return;
        }

        var required = requiredSchedules(regular, findApprovedAbsences(workDay));
        // The day may already be over once the remaining punches are recorded.
        if (!required.isEmpty() && required.getLast().getEvent() != null) {
            updateWorkDayAfterPunch(workDay, required);
            return;
        }
        creditWorkedMinutes(workDay, required);
        if (meetsRequiredMinutes(workDay)) {
            workDay.setStatus("COMPLETED");
        } else if (isAdjustment || required.isEmpty()) {
            workDay.setStatus("INCOMPLETE");
        }
    }

    private List<Request> findApprovedTimeCredits(WorkDay workDay) {
        var start = workDay.getWorkDate().atStartOfDay(ZONE).toOffsetDateTime();
        return requestRepository.findApprovedTimeCreditsByUser(workDay.getUser().getId(), start, start.plusDays(1));
    }

    // Adjustments credit time but do not excuse the employee from punching.
    private List<Request> findApprovedAbsences(WorkDay workDay) {
        return findApprovedTimeCredits(workDay).stream()
                .filter(request -> request.getForm().getType() != FormType.ATTENDANCE_ADJUSTMENT).toList();
    }

    // Leave out punch pairs that approved absences cover completely.
    private List<WorkSchedule> requiredSchedules(List<WorkSchedule> regular, List<Request> absences) {
        var required = new ArrayList<WorkSchedule>();
        for (int i = 1; i < regular.size(); i += 2) {
            var pair = List.of(regular.get(i - 1), regular.get(i));
            if (hasPunches(pair) || expectedTime(pair.getFirst(), absences).isBefore(expectedTime(pair.getLast(), absences))) {
                required.addAll(pair);
            }
        }
        return required;
    }

    /** Returns when the employee must arrive or may leave, given absences ordered by start time. */
    private OffsetDateTime expectedTime(WorkSchedule schedule, List<Request> absences) {
        var workDay = schedule.getWorkDay();
        var shift = workDay.getShift();
        var time = schedule.getScheduledTime();
        if ("CHECK_IN".equals(schedule.getEventType())) {
            for (var absence : absences) {
                if (!absence.getStartAt().isAfter(time) && absence.getEndAt().isAfter(time)) {
                    time = isDuringBreak(workDay, absence.getEndAt())
                            ? atWorkDate(workDay, shift.getBreakEndTime()) : absence.getEndAt();
                }
            }
            return time;
        }
        for (var absence : absences.reversed()) {
            if (absence.getStartAt().isBefore(time) && !absence.getEndAt().isBefore(time)) {
                // An absence starting right after the break lets the employee leave before it.
                time = isDuringBreak(workDay, absence.getStartAt().minusNanos(1))
                        ? atWorkDate(workDay, shift.getBreakStartTime()) : absence.getStartAt();
            }
        }
        return time;
    }

    private OffsetDateTime atWorkDate(WorkDay workDay, LocalTime time) {
        return workDay.getWorkDate().atTime(time).atZone(ZONE).toOffsetDateTime();
    }

    private boolean isDuringBreak(WorkDay workDay, OffsetDateTime time) {
        var shift = workDay.getShift();
        var local = time.atZoneSameInstant(ZONE).toLocalTime();
        return shift.getBreakStartTime() != null && shift.getBreakEndTime() != null
                && !local.isBefore(shift.getBreakStartTime()) && local.isBefore(shift.getBreakEndTime());
    }

    // Count each approved minute of the shift once, unless the employee was working or on a break.
    private int calculateCreditedMinutes(WorkDay workDay, List<Request> credits, List<WorkSchedule> punched) {
        int minutes = 0;
        var remaining = credits.stream().mapToInt(credit -> paidMinutes(workDay, credit)).toArray();
        var end = atWorkDate(workDay, workDay.getShift().getEndTime());
        for (var time = atWorkDate(workDay, workDay.getShift().getStartTime()); time.isBefore(end); time = time.plusMinutes(1)) {
            if (isDuringBreak(workDay, time)) {
                continue;
            }
            boolean isCredited = false;
            for (int i = 0; i < remaining.length; i++) {
                var credit = credits.get(i);
                if (!credit.getStartAt().isAfter(time) && credit.getEndAt().isAfter(time) && remaining[i]-- > 0) {
                    isCredited = true;
                }
            }
            if (isCredited && !isWorking(punched, time)) {
                minutes++;
            }
        }
        return minutes;
    }

    // Only leave has unpaid time. Other requests count in full.
    private int paidMinutes(WorkDay workDay, Request request) {
        return request.getForm().getType() == FormType.LEAVE
                ? requestLimitService.getPaidMinutes(request, workDay.getWorkDate()) : Integer.MAX_VALUE;
    }

    private boolean isWorking(List<WorkSchedule> punched, OffsetDateTime time) {
        for (int i = 1; i < punched.size(); i += 2) {
            if (!time.isBefore(punched.get(i - 1).getEvent().getEventTime())
                    && time.isBefore(punched.get(i).getEvent().getEventTime())) {
                return true;
            }
        }
        return false;
    }

    private void creditWorkedMinutes(WorkDay workDay, List<WorkSchedule> regular) {
        var credits = findApprovedTimeCredits(workDay);
        var punched = countedPunches(regular, credits);
        int minutes = calculateCreditedMinutes(workDay, credits, punched)
                + (punched.isEmpty() ? 0 : calculateWorkedMinutes(workDay, punched));
        // Minutes credited earlier must not shrink.
        workDay.setWorkedMinutes((short) Math.max(workDay.getWorkedMinutes(), minutes));
    }

    // A missing punch voids the recorded time unless an approved adjustment covers for it.
    private List<WorkSchedule> countedPunches(List<WorkSchedule> regular, List<Request> credits) {
        if (regular.stream().allMatch(slot -> slot.getEvent() != null)) {
            return regular;
        }
        var punched = new ArrayList<WorkSchedule>();
        if (credits.stream().anyMatch(credit -> credit.getForm().getType() == FormType.ATTENDANCE_ADJUSTMENT)) {
            for (int i = 1; i < regular.size(); i += 2) {
                var pair = List.of(regular.get(i - 1), regular.get(i));
                if (pair.stream().allMatch(slot -> slot.getEvent() != null)) {
                    punched.addAll(pair);
                }
            }
        }
        return punched;
    }

    private boolean hasPunches(List<WorkSchedule> schedules) {
        return schedules.stream().anyMatch(schedule -> schedule.getEvent() != null);
    }

    private void cancelSchedules(List<WorkSchedule> schedules) {
        schedules.forEach(schedule -> schedule.setStatus("CANCELLED"));
        // Hibernate inserts before updating, which would break the active slot constraint.
        workScheduleRepository.flush();
    }

    private WorkSchedule createWorkSchedule(WorkDay workDay, String workMode, String eventType,
            LocalTime scheduledTime) {
        if (scheduledTime == null) {
            throw new InvalidWorkScheduleException();
        }

        var schedule = new WorkSchedule();
        schedule.setWorkDay(workDay);
        schedule.setWorkMode(workMode);
        schedule.setEventType(eventType);
        schedule.setScheduledTime(atWorkDate(workDay, scheduledTime));
        return schedule;
    }

    // An approved late arrival keeps check-in open until one window after the approved time.
    private boolean isCheckInOpen(WorkSchedule checkIn, List<Request> absences, OffsetDateTime now) {
        return !now.isBefore(checkIn.getScheduledTime().minusMinutes(punchWindowMinutes()))
                && !now.isAfter(expectedTime(checkIn, absences).plusMinutes(punchWindowMinutes()));
    }

    private WorkSchedule resolveOfficeSchedule(List<WorkSchedule> schedules, List<Request> absences,
            OffsetDateTime now) {
        if (schedules.size() != 2
                || schedules.stream().anyMatch(schedule -> !"OFFICE".equals(schedule.getWorkMode()))) {
            throw new InvalidWorkScheduleException();
        }

        var checkOut = schedules.getLast();
        if (!now.isBefore(expectedTime(checkOut, absences))) {
            return checkOut;
        }
        return isCheckInOpen(schedules.getFirst(), absences, now) ? schedules.getFirst() : null;
    }

    private WorkSchedule resolveFieldSchedule(List<WorkSchedule> schedules, List<Request> absences,
            OffsetDateTime now) {
        // Half a day of leave or a shift without a break leaves a single punch pair.
        if (schedules.size() == 2 && schedules.stream().allMatch(slot -> "FIELD".equals(slot.getWorkMode()))) {
            return resolvePhotoSchedule(schedules.getFirst(), schedules.getLast(), absences, now);
        }
        if (schedules.size() != 4 || schedules.stream().anyMatch(slot -> !"FIELD".equals(slot.getWorkMode()))) {
            throw new InvalidWorkScheduleException();
        }

        // Switch to the afternoon pair when its check-in window opens.
        int offset = now.isBefore(schedules.get(2).getScheduledTime().minusMinutes(punchWindowMinutes())) ? 0 : 2;
        return resolvePhotoSchedule(schedules.get(offset), schedules.get(offset + 1), absences, now);
    }

    private WorkSchedule resolveBusinessTripSchedule(List<WorkSchedule> schedules, List<Request> absences,
            OffsetDateTime now) {
        if (schedules.size() != 2 || schedules.stream().anyMatch(slot -> !"BUSINESS_TRIP".equals(slot.getWorkMode()))) {
            throw new InvalidWorkScheduleException();
        }
        return resolvePhotoSchedule(schedules.getFirst(), schedules.getLast(), absences, now);
    }

    private WorkSchedule resolvePhotoSchedule(WorkSchedule entry, WorkSchedule exit, List<Request> absences,
            OffsetDateTime now) {
        if (!now.isBefore(expectedTime(exit, absences).minusMinutes(punchWindowMinutes()))) {
            return exit;
        }
        return isCheckInOpen(entry, absences, now) ? entry : null;
    }

    private String determinePunchStatus(WorkSchedule schedule, OffsetDateTime punchTime) {
        var scheduledTime = schedule.getScheduledTime();
        if ("CHECK_OUT".equals(schedule.getEventType())) {
            if (punchTime.isBefore(scheduledTime)) return "EARLY";
            return punchTime.isAfter(scheduledTime.plusMinutes(punchWindowMinutes())) ? "LATE" : "DEDICATED";
        }
        return punchTime.isAfter(scheduledTime) ? "LATE" : "EARLY";
    }

    private List<WorkSchedule> regularSchedules(AttendancePlan plan) {
        return plan.schedules().stream().filter(slot -> !"OVERTIME".equals(slot.getWorkMode())).toList();
    }

    private List<WorkSchedule> overtimeSchedules(AttendancePlan plan) {
        return plan.schedules().stream().filter(slot -> "OVERTIME".equals(slot.getWorkMode())).toList();
    }

    private void updateWorkDayAfterPunch(WorkDay workDay, List<WorkSchedule> regular) {
        if (regular.getLast().getEvent() == null) {
            // An approved adjustment may already have settled the day.
            if ("PENDING".equals(workDay.getStatus())) {
                workDay.setStatus("IN_PROGRESS");
            }
            return;
        }

        regular.stream().filter(slot -> slot.getEvent() == null).forEach(slot -> slot.setStatus("MISSED"));
        creditWorkedMinutes(workDay, regular);
        workDay.setStatus(meetsRequiredMinutes(workDay) ? "COMPLETED" : "INCOMPLETE");
    }

    private boolean meetsRequiredMinutes(WorkDay workDay) {
        return workDay.getWorkedMinutes() + workDay.getGraceWindowMinutes() >= requiredWorkingMinutes;
    }

    private int punchWindowMinutes() {
        return getSettings().punchWindowMinutes();
    }

    private int calculateWorkedMinutes(WorkDay workDay, List<WorkSchedule> regular) {
        var scheduledStart = regular.getFirst().getScheduledTime().toInstant();
        var scheduledEnd = regular.getLast().getScheduledTime().toInstant();
        var workedDuration = Duration.ZERO;
        for (int i = 1; i < regular.size(); i += 2) {
            var workStart = regular.get(i - 1).getEvent().getEventTime().toInstant();
            var workEnd = regular.get(i).getEvent().getEventTime().toInstant();
            if (workStart.isBefore(scheduledStart)) workStart = scheduledStart;
            if (workEnd.isAfter(scheduledEnd)) workEnd = scheduledEnd;
            if (!workEnd.isAfter(workStart)) continue;
            workedDuration = workedDuration.plus(Duration.between(workStart, workEnd));

            // Multiple punch pairs already exclude the actual break.
            var shift = workDay.getShift();
            if (regular.size() == 2 && shift.getBreakStartTime() != null && shift.getBreakEndTime() != null) {
                var breakStart = workDay.getWorkDate().atTime(shift.getBreakStartTime()).atZone(ZONE).toInstant();
                var breakEnd = workDay.getWorkDate().atTime(shift.getBreakEndTime()).atZone(ZONE).toInstant();
                var breakOverlap = Duration.between(
                        workStart.isAfter(breakStart) ? workStart : breakStart,
                        workEnd.isBefore(breakEnd) ? workEnd : breakEnd);
                if (breakOverlap.isPositive()) workedDuration = workedDuration.minus(breakOverlap);
            }
        }
        return (int) workedDuration.toMinutes();
    }

    private AttendanceResponse toAttendanceResponse(AttendancePlan plan) {
        var workDay = plan.workDay();
        var shift = workDay.getShift();
        var regular = regularSchedules(plan);
        var absences = findApprovedAbsences(workDay);
        var required = requiredSchedules(regular, absences);
        // Days off have only overtime punches.
        var main = regular.isEmpty() ? plan.schedules() : regular;
        var scheduleResponses = Stream.concat(regular.stream(), overtimeSchedules(plan).stream()).map(schedule -> {
            var event = schedule.getEvent();
            var eventResponse = event == null ? null
                    : new AttendanceResponse.EventResponse(
                            event.getEventTime(), event.getLatitude(), event.getLongitude(),
                            attendancePhotoUrl(schedule));
            return new AttendanceResponse.ScheduleResponse(schedule.getWorkMode(), schedule.getEventType(),
                    schedule.getScheduledTime(),
                    !regular.contains(schedule) ? schedule.getScheduledTime()
                            : required.contains(schedule) ? expectedTime(schedule, absences) : null,
                    schedule.getStatus(), eventResponse);
        }).toList();

        return new AttendanceResponse(workDay.getWorkDate(), scheduleResponses.getFirst().workMode(),
                workDay.getProject().getName(),
                shift.getName(), shift.getWorkingDays(),
                main.getFirst().getScheduledTime().atZoneSameInstant(ZONE).toLocalTime(),
                main.getLast().getScheduledTime().atZoneSameInstant(ZONE).toLocalTime(),
                shift.getBreakStartTime(), shift.getBreakEndTime(), workDay.getStatus(),
                workDay.getWorkedMinutes(), scheduleResponses);
    }

    private String attendancePhotoUrl(WorkSchedule schedule) {
        if ("OFFICE".equals(schedule.getWorkMode())) {
            return null;
        }
        String key = schedule.getEvent().getPhotoUrl();
        return key == null || key.isBlank() ? null : imageStorage.getUrl(key);
    }

    @Transactional(readOnly = true)
    public boolean hasAttendanceForProject(UUID projectId) {
        return attendanceEventRepository.existsByWorkScheduleWorkDayProjectId(projectId);
    }
}
