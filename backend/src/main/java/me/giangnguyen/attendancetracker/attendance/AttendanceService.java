package me.giangnguyen.attendancetracker.attendance;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.attendance.day.WorkDay;
import me.giangnguyen.attendancetracker.attendance.day.WorkDayRepository;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceMonthResponse;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceMonthSummaryResponse;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceRequest;
import me.giangnguyen.attendancetracker.attendance.dto.AttendancePlan;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceResponse;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceMonthTotalsResponse;
import me.giangnguyen.attendancetracker.attendance.exception.AttendanceDayNotFoundException;
import me.giangnguyen.attendancetracker.attendance.exception.InvalidWorkScheduleException;
import me.giangnguyen.attendancetracker.attendance.exception.NonWorkingDayException;
import me.giangnguyen.attendancetracker.attendance.schedule.WorkSchedule;
import me.giangnguyen.attendancetracker.attendance.schedule.WorkScheduleRepository;
import me.giangnguyen.attendancetracker.common.exception.InvalidImageException;
import me.giangnguyen.attendancetracker.common.util.ImageStorageUtil;
import me.giangnguyen.attendancetracker.request.Request;
import me.giangnguyen.attendancetracker.request.RequestService;
import me.giangnguyen.attendancetracker.user.User;
import me.giangnguyen.attendancetracker.user.UserService;

@Service
@RequiredArgsConstructor
public class AttendanceService {
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private final WorkDayRepository workDayRepository;
    private final WorkScheduleRepository workScheduleRepository;
    private final AttendanceEventRepository attendanceEventRepository;
    private final UserService userService;
    private final RequestService requestService;
    private final ImageStorageUtil imageStorage;

    @Value("${app.attendance.punch-window-minutes}")
    private int punchWindowMinutes;

    @Value("${app.attendance.required-working-minutes}")
    private int requiredWorkingMinutes;

    @Value("${app.attendance.grace-window-minutes}")
    private int graceWindowMinutes;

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
                var overtime = recordedSeconds(day.getWorkDate(), slots);
                int extraSeconds = overtime.isEmpty() ? day.getOtMinutes() * 60 : overtime.cardinality();
                if (day.getWorkedMinutes() == 0 && extraSeconds == 0) continue;

                // Keep month-wide filter options independent of the selected chart rows.
                hasMonthlyHours = true;
                if (userId != null && !user.id().equals(userId)) continue;
                if (projectId != null && !day.getProject().getId().equals(projectId)) continue;
                if (!selectedDates.contains(day.getWorkDate())) continue;

                hasSelectedHours = true;
                if (meetsRequiredMinutes(day.getWorkedMinutes())) workDays++;
                overtimeSeconds += extraSeconds;
            }
            if (hasMonthlyHours) users.add(user);
            if (hasSelectedHours) {
                totals.add(new AttendanceMonthTotalsResponse.Total(user.id(), workDays, secondsToHours(overtimeSeconds)));
            }
        }
        return new AttendanceMonthTotalsResponse(projects, users, totals);
    }

    private List<LocalDate> resolveAttendanceDates(YearMonth month, List<LocalDate> dates, LocalDate from, LocalDate to) {
        if (dates != null) {
            if (dates.isEmpty() || from != null || to != null
                    || dates.stream().anyMatch(date -> date == null || !YearMonth.from(date).equals(month))) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select dates within the requested month");
            }
            return dates.stream().distinct().toList();
        }
        if (from == null && to == null) {
            return month.atDay(1).datesUntil(month.atEndOfMonth().plusDays(1)).toList();
        }
        if (from == null || to == null || from.isAfter(to)
                || !YearMonth.from(from).equals(month) || !YearMonth.from(to).equals(month)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid attendance date range");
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
                case "COMPLETED" -> completedDays++;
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
        if (day == null || "LEAVE".equals(day.getStatus())) {
            return new AttendanceMonthSummaryResponse.Day(date, day == null ? null : day.getStatus(),
                    null, null, null, List.of());
        }

        var regular = slots.stream().filter(s -> !"OVERTIME".equals(s.getWorkMode())).toList();
        var extra = slots.stream().filter(s -> "OVERTIME".equals(s.getWorkMode())).toList();
        var overtime = recordedSeconds(date, extra);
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
        if (overtime.isEmpty() && day.getOtMinutes() > 0) {
            ranges.add(new AttendanceMonthSummaryResponse.TimeRange("overtimeHours", null, day.getOtMinutes() * 60));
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
        return recordAttendanceAt(user, request, file, OffsetDateTime.now(ZONE));
    }

    AttendanceResponse recordAttendanceAt(User user, AttendanceRequest request,
            MultipartFile file, OffsetDateTime punchTime) {
        var plan = getOrCreateAttendancePlan(user, punchTime.toLocalDate());
        var regular = regularSchedules(plan);
        if (regular.isEmpty()) {
            throw new InvalidWorkScheduleException();
        }

        // The saved plan includes approved changes to the user's default work mode.
        var currentSchedule = switch (regular.getFirst().getWorkMode()) {
            case "OFFICE" -> resolveOfficeSchedule(regular, punchTime);
            case "FIELD" -> resolveFieldSchedule(regular, punchTime);
            case "BUSINESS_TRIP" -> resolveBusinessTripSchedule(regular, punchTime);
            default -> throw new InvalidWorkScheduleException();
        };
        if (!"WAITING".equals(currentSchedule.getStatus()) || currentSchedule.getEvent() != null) {
            throw new InvalidWorkScheduleException();
        }

        var event = new AttendanceEvent();
        event.setWorkSchedule(currentSchedule);
        event.setEventTime(punchTime);
        event.setLatitude(request.latitude());
        event.setLongitude(request.longitude());
        if (!"OFFICE".equals(currentSchedule.getWorkMode())) {
            event.setPhotoUrl(uploadPunchPhoto(file));
        }
        currentSchedule.setEvent(attendanceEventRepository.save(event));

        currentSchedule.setStatus(determinePunchStatus(currentSchedule, punchTime));
        updateWorkDayAfterPunch(plan.workDay(), regular);
        return toAttendanceResponse(plan);
    }

    private String uploadPunchPhoto(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidImageException("A photo is required for this attendance mode.");
        }

        String key;
        try {
            key = imageStorage.uploadImage(file, "attendance");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }

        // Object storage does not participate in the database transaction.
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status == STATUS_ROLLED_BACK) {
                        imageStorage.deleteImage(key);
                    }
                }
            });
        }
        return key;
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
        var schedules = workScheduleRepository
                .findByWorkDayIdAndStatusNotOrderByScheduledTime(workDay.getId(), "CANCELLED");
        // Return error if the schedules is cancelled or empty
        if (schedules.isEmpty() || "LEAVE".equals(workDay.getStatus())) {
            throw new InvalidWorkScheduleException();
        }
        return new AttendancePlan(workDay, schedules);
    }

    private AttendancePlan createAttendancePlan(User user, LocalDate date) {
        var approvedRequest = requestService.findApprovedRequestForDate(user.getId(), date);

        // If the user has a default shift, check if the date is a working day for that shift
        if (approvedRequest.isEmpty()) {
            var defaultShift = user.getDefaultShift();
            if (defaultShift != null && !defaultShift.getWorkingDays().contains(date.getDayOfWeek().getValue())) {
                throw new NonWorkingDayException();
            }
        }

        String workMode = approvedRequest.map(request -> request.getForm().getType().name()).orElse(user.getDefaultWorkMode());
        var project = approvedRequest.map(Request::getProject).orElse(user.getDefaultProject());
        var shift = approvedRequest.map(Request::getShift).orElse(user.getDefaultShift());
        if (project == null || shift == null || workMode == null
                || !List.of("OFFICE", "FIELD", "BUSINESS_TRIP").contains(workMode)) {
            throw new InvalidWorkScheduleException();
        }

        var workDay = new WorkDay();
        workDay.setUser(user);
        workDay.setWorkDate(date);
        workDay.setProject(project);
        workDay.setShift(shift);

        var schedules = new ArrayList<WorkSchedule>();
        schedules.add(createWorkSchedule(workDay, workMode, "CHECK_IN", shift.getStartTime()));

        // Add break schedules for FIELD work mode (4 times a day for attendance tracking)
        if ("FIELD".equals(workMode)) {
            schedules.add(createWorkSchedule(workDay, workMode, "CHECK_OUT", shift.getBreakStartTime()));
            schedules.add(createWorkSchedule(workDay, workMode, "CHECK_IN", shift.getBreakEndTime()));
        }

        schedules.add(createWorkSchedule(workDay, workMode, "CHECK_OUT", shift.getEndTime()));
        workDayRepository.save(workDay);
        workScheduleRepository.saveAll(schedules);
        return new AttendancePlan(workDay, schedules);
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
        schedule.setScheduledTime(workDay.getWorkDate().atTime(scheduledTime).atZone(ZONE).toOffsetDateTime());
        return schedule;
    }

    private WorkSchedule resolveOfficeSchedule(List<WorkSchedule> schedules, OffsetDateTime now) {
        if (schedules.size() != 2
                || schedules.stream().anyMatch(schedule -> !"OFFICE".equals(schedule.getWorkMode()))) {
            throw new InvalidWorkScheduleException();
        }

        var checkOut = schedules.getLast();
        if (!now.isBefore(checkOut.getScheduledTime())) {
            return checkOut;
        }
        var checkIn = schedules.getFirst();
        var start = checkIn.getScheduledTime();
        if (now.isBefore(start.minusMinutes(punchWindowMinutes))
                || now.isAfter(start.plusMinutes(punchWindowMinutes))) {
            throw new InvalidWorkScheduleException();
        }
        return checkIn;
    }

    private WorkSchedule resolveFieldSchedule(List<WorkSchedule> schedules, OffsetDateTime now) {
        if (schedules.size() != 4 || schedules.stream().anyMatch(slot -> !"FIELD".equals(slot.getWorkMode()))) {
            throw new InvalidWorkScheduleException();
        }

        // Switch to the afternoon pair when its check-in window opens.
        int offset = now.isBefore(schedules.get(2).getScheduledTime().minusMinutes(punchWindowMinutes)) ? 0 : 2;
        return resolvePhotoSchedule(schedules.get(offset), schedules.get(offset + 1), now);
    }

    private WorkSchedule resolveBusinessTripSchedule(List<WorkSchedule> schedules, OffsetDateTime now) {
        if (schedules.size() != 2 || schedules.stream().anyMatch(slot -> !"BUSINESS_TRIP".equals(slot.getWorkMode()))) {
            throw new InvalidWorkScheduleException();
        }
        return resolvePhotoSchedule(schedules.getFirst(), schedules.getLast(), now);
    }

    private WorkSchedule resolvePhotoSchedule(WorkSchedule entry, WorkSchedule exit, OffsetDateTime now) {
        if (!now.isBefore(exit.getScheduledTime().minusMinutes(punchWindowMinutes))) {
            return exit;
        }

        var start = entry.getScheduledTime();
        if (now.isBefore(start.minusMinutes(punchWindowMinutes))
                || now.isAfter(start.plusMinutes(punchWindowMinutes))) {
            throw new InvalidWorkScheduleException();
        }
        return entry;
    }

    private String determinePunchStatus(WorkSchedule schedule, OffsetDateTime punchTime) {
        var scheduledTime = schedule.getScheduledTime();
        if ("CHECK_OUT".equals(schedule.getEventType())) {
            if (punchTime.isBefore(scheduledTime)) return "EARLY";
            return punchTime.isAfter(scheduledTime.plusMinutes(punchWindowMinutes)) ? "LATE" : "DEDICATED";
        }
        return punchTime.isAfter(scheduledTime) ? "LATE" : "EARLY";
    }

    private List<WorkSchedule> regularSchedules(AttendancePlan plan) {
        return plan.schedules().stream().filter(slot -> !"OVERTIME".equals(slot.getWorkMode())).toList();
    }

    private void updateWorkDayAfterPunch(WorkDay workDay, List<WorkSchedule> regular) {
        if (regular.getLast().getEvent() == null) {
            workDay.setStatus("IN_PROGRESS");
            return;
        }

        var missing = regular.stream().filter(slot -> slot.getEvent() == null).toList();
        if (!missing.isEmpty()) {
            missing.forEach(slot -> slot.setStatus("MISSED"));
            workDay.setStatus("INCOMPLETE");
            return;
        }

        int workedMinutes = calculateWorkedMinutes(workDay, regular);
        workDay.setWorkedMinutes((short) workedMinutes);
        workDay.setStatus(meetsRequiredMinutes(workedMinutes)
                ? "COMPLETED" : "INCOMPLETE");
    }

    private boolean meetsRequiredMinutes(int workedMinutes) {
        return workedMinutes + graceWindowMinutes >= requiredWorkingMinutes;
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
        var scheduleResponses = (regular.isEmpty() ? plan.schedules() : regular).stream().map(schedule -> {
            var event = schedule.getEvent();
            var eventResponse = event == null ? null
                    : new AttendanceResponse.EventResponse(
                            event.getEventTime(), event.getLatitude(), event.getLongitude(),
                            attendancePhotoUrl(schedule));
            return new AttendanceResponse.ScheduleResponse(schedule.getWorkMode(), schedule.getEventType(),
                    schedule.getScheduledTime(), schedule.getStatus(), eventResponse);
        }).toList();

        return new AttendanceResponse(workDay.getWorkDate(), scheduleResponses.getFirst().workMode(),
                workDay.getProject().getName(),
                shift.getName(), shift.getWorkingDays(),
                scheduleResponses.getFirst().scheduledTime().atZoneSameInstant(ZONE).toLocalTime(),
                scheduleResponses.getLast().scheduledTime().atZoneSameInstant(ZONE).toLocalTime(),
                shift.getBreakStartTime(), shift.getBreakEndTime(), workDay.getStatus(),
                workDay.getWorkedMinutes(), scheduleResponses);
    }

    private String attendancePhotoUrl(WorkSchedule schedule) {
        if (!"FIELD".equals(schedule.getWorkMode()) && !"BUSINESS_TRIP".equals(schedule.getWorkMode())) {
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
