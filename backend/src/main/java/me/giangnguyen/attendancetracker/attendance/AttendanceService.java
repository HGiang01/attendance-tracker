package me.giangnguyen.attendancetracker.attendance;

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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.attendance.day.WorkDay;
import me.giangnguyen.attendancetracker.attendance.day.WorkDayRepository;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceMonthResponse;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceMonthSummaryResponse;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceOfficeRequest;
import me.giangnguyen.attendancetracker.attendance.dto.AttendancePlan;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceResponse;
import me.giangnguyen.attendancetracker.attendance.exception.AttendanceDayNotFoundException;
import me.giangnguyen.attendancetracker.attendance.exception.InvalidWorkScheduleException;
import me.giangnguyen.attendancetracker.attendance.exception.NonWorkingDayException;
import me.giangnguyen.attendancetracker.attendance.schedule.WorkSchedule;
import me.giangnguyen.attendancetracker.attendance.schedule.WorkScheduleRepository;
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

    @Value("${app.attendance.punch-window-minutes}")
    private int punchWindowMinutes;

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

        return new AttendanceMonthSummaryResponse(
            // Ensure the days are in order and include all days of the month, even if there is no attendance data for that day.
            start.datesUntil(end.plusDays(1))
                .map(date -> summarizeDay(date, days.get(date), schedules.getOrDefault(date, List.of())))
                .toList()
            );
    }

    // Each bit represents one local minute. Remove overlaps before stacking the durations.
    private AttendanceMonthSummaryResponse.Day summarizeDay(LocalDate date, WorkDay day, List<WorkSchedule> slots) {
        if (day == null || "LEAVE".equals(day.getStatus())) {
            return new AttendanceMonthSummaryResponse.Day(date, day == null ? null : day.getStatus(),
                    null, 0, 0, 0, 0, 0, 0, 0);
        }

        var regular = slots.stream().filter(s -> !"OVERTIME".equals(s.getWorkMode())).toList();
        var extra = slots.stream().filter(s -> "OVERTIME".equals(s.getWorkMode())).toList();
        var overtime = recordedMinutes(date, extra);
        var worked = recordedMinutes(date, regular);
        var earlyArrival = new BitSet();
        var lateArrival = new BitSet();
        var earlyDeparture = new BitSet();
        var lateDeparture = new BitSet();
        var lunch = new BitSet();
        String mode = extra.isEmpty() ? null : "OVERTIME";

        if (!regular.isEmpty()) {
            var first = regular.getFirst();
            var last = regular.getLast();
            mode = first.getWorkMode();
            int start = minute(date, first.getScheduledTime());
            int end = minute(date, last.getScheduledTime());
            if ("CHECK_IN".equals(first.getEventType()) && first.getEvent() != null) {
                int arrival = minute(date, first.getEvent().getEventTime());
                if ("OFFICE".equals(mode)) {
                    int opensAt = minute(date, first.getScheduledTime().minusMinutes(2L * punchWindowMinutes));
                    int onTimeStart = minute(date, first.getScheduledTime().minusMinutes(punchWindowMinutes));
                    earlyArrival = interval(Math.max(arrival, opensAt), onTimeStart);
                } else {
                    earlyArrival = interval(arrival, start);
                }
                lateArrival = interval(start, Math.min(arrival, end));
            }
            if ("CHECK_OUT".equals(last.getEventType()) && last.getEvent() != null) {
                int departure = minute(date, last.getEvent().getEventTime());
                earlyDeparture = interval(Math.max(start, departure), end);
                lateDeparture = interval(end, departure);
            }
            worked.and(interval(start, end));
            var shift = day.getShift();
            if (shift.getBreakStartTime() != null && shift.getBreakEndTime() != null) {
                var plannedBreak = interval(shift.getBreakStartTime().toSecondOfDay() / 60,
                        shift.getBreakEndTime().toSecondOfDay() / 60);
                lateArrival.andNot(plannedBreak);
                earlyDeparture.andNot(plannedBreak);
                lunch.or(plannedBreak);
                lunch.and(worked);
            }
            // Field staff punch out and back in for lunch.
            if (regular.size() >= 3 && "CHECK_OUT".equals(regular.get(1).getEventType())
                    && "CHECK_IN".equals(regular.get(2).getEventType())
                    && regular.get(1).getEvent() != null && regular.get(2).getEvent() != null) {
                lunch = interval(minute(date, regular.get(1).getEvent().getEventTime()),
                        minute(date, regular.get(2).getEvent().getEventTime()));
            }
        }

        boolean overlapsWork = worked.intersects(overtime);
        for (var segment : List.of(earlyArrival, lateArrival, worked, lunch, earlyDeparture, lateDeparture)) {
            segment.andNot(overtime);
        }
        worked.andNot(lunch);
        int regularMinutes = worked.cardinality();
        // Preserve the saved total for completed shifts, including rounding at punch time.
        if (!overlapsWork && day.getWorkedMinutes() > 0 && "COMPLETED".equals(day.getStatus())) {
            regularMinutes = day.getWorkedMinutes();
        }
        int overtimeMinutes = overtime.isEmpty() ? day.getOtMinutes() : overtime.cardinality();
        return new AttendanceMonthSummaryResponse.Day(date, day.getStatus(), mode,
                earlyArrival.cardinality() / 60d, lateArrival.cardinality() / 60d, regularMinutes / 60d,
                lunch.cardinality() / 60d, earlyDeparture.cardinality() / 60d,
                lateDeparture.cardinality() / 60d, overtimeMinutes / 60d);
    }

    // Pair adjacent planned punches only, so a missing checkout never spans the next shift.
    private BitSet recordedMinutes(LocalDate date, List<WorkSchedule> slots) {
        var minutes = new BitSet();
        for (int i = 1; i < slots.size(); i++) {
            var in = slots.get(i - 1);
            var out = slots.get(i);
            if ("CHECK_IN".equals(in.getEventType()) && "CHECK_OUT".equals(out.getEventType())
                    && in.getEvent() != null && out.getEvent() != null) {
                minutes.or(interval(minute(date, in.getEvent().getEventTime()),
                        minute(date, out.getEvent().getEventTime())));
            }
        }
        return minutes;
    }

    private int minute(LocalDate date, OffsetDateTime time) {
        long elapsed = Duration.between(date.atStartOfDay(ZONE).toInstant(), time.toInstant()).toMinutes();
        return (int) Math.clamp(elapsed, 0, 1440);
    }

    private BitSet interval(int start, int end) {
        var minutes = new BitSet();
        if (end > start) minutes.set(start, end);
        return minutes;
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
    public AttendanceResponse recordAttendance(UUID userId, AttendanceOfficeRequest request) {
        User user = userService.lockActiveUser(userId);
        requireAttendance(user);
        return recordAttendanceAt(user, request, OffsetDateTime.now(ZONE));
    }

    AttendanceResponse recordAttendanceAt(User user, AttendanceOfficeRequest request, OffsetDateTime punchTime) {
        var plan = getOrCreateAttendancePlan(user, punchTime.toLocalDate());
        var currentSchedule = resolveOfficeSchedule(plan.schedules(), punchTime);
        if (!"WAITING".equals(currentSchedule.getStatus()) || currentSchedule.getEvent() != null) {
            throw new InvalidWorkScheduleException();
        }

        var event = new AttendanceEvent();
        event.setWorkSchedule(currentSchedule);
        event.setEventTime(punchTime);
        event.setLatitude(request.latitude());
        event.setLongitude(request.longitude());
        currentSchedule.setEvent(attendanceEventRepository.save(event));

        currentSchedule.setStatus(determinePunchStatus(currentSchedule, punchTime));
        boolean completed = plan.schedules().stream().allMatch(schedule -> schedule.getEvent() != null);
        plan.workDay().setStatus(completed ? "COMPLETED" : "IN_PROGRESS");
        if ("CHECK_OUT".equals(currentSchedule.getEventType())) {
            finalizeOfficeDay(plan);
        }
        return toAttendanceResponse(plan);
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

        String workMode = approvedRequest.map(Request::getRequestTypeCode).orElse(user.getDefaultWorkMode());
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
        schedules.add(createWorkSchedule(workDay, workMode, "CHECK_OUT", shift.getEndTime()));

        // Add break schedules for FIELD work mode (4 times a day for attendance tracking)
        if ("FIELD".equals(workMode)) {
            schedules.add(createWorkSchedule(workDay, workMode, "CHECK_OUT", shift.getBreakStartTime()));
            schedules.add(createWorkSchedule(workDay, workMode, "CHECK_IN", shift.getBreakEndTime()));
        }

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

        var opensAt = schedules.getFirst().getScheduledTime().minusMinutes(2L * punchWindowMinutes);
        if (now.isBefore(opensAt)) {
            throw new InvalidWorkScheduleException();
        }

        var checkOutSchedule = schedules.getLast();
        return now.isBefore(checkOutSchedule.getScheduledTime()) ? schedules.getFirst() : checkOutSchedule;
    }

    private String determinePunchStatus(WorkSchedule schedule, OffsetDateTime punchTime) {
        var scheduledTime = schedule.getScheduledTime();

        if ("CHECK_OUT".equals(schedule.getEventType())) {
            return determineCheckOutStatus(scheduledTime, punchTime);
        }

        // CHECK_IN
        return determineCheckInStatus(scheduledTime, punchTime);
    }

    private String determineCheckInStatus(OffsetDateTime scheduledTime, OffsetDateTime punchTime) {
        var onTimeStart = scheduledTime.minusMinutes(punchWindowMinutes);

        if (punchTime.isBefore(onTimeStart)) {
            return "EARLY";
        }

        return punchTime.isAfter(scheduledTime) ? "LATE" : "ON_TIME";
    }

    private String determineCheckOutStatus(OffsetDateTime scheduledTime, OffsetDateTime punchTime) {
        var onTimeDeadline = scheduledTime.plusMinutes(punchWindowMinutes);

        if (punchTime.isAfter(onTimeDeadline)) {
            return "LATE";
        }

        return "ON_TIME";
    }

    private void finalizeOfficeDay(AttendancePlan plan) {
        var workDay = plan.workDay();
        var checkInSchedule = plan.schedules().getFirst();
        var checkOutSchedule = plan.schedules().getLast();
        if (checkInSchedule.getEvent() == null) {
            checkInSchedule.setStatus("MISSED");
            return;
        }

        var workStart = checkInSchedule.getEvent().getEventTime().toInstant();
        var workEnd = checkOutSchedule.getEvent().getEventTime().toInstant();
        var scheduledStart = checkInSchedule.getScheduledTime().toInstant();
        var scheduledEnd = checkOutSchedule.getScheduledTime().toInstant();
        if (workStart.isBefore(scheduledStart))
            workStart = scheduledStart;
        if (workEnd.isAfter(scheduledEnd))
            workEnd = scheduledEnd;

        var workedDuration = Duration.between(workStart, workEnd);
        var shift = workDay.getShift();
        if (shift.getBreakStartTime() != null && shift.getBreakEndTime() != null) {
            var breakStart = workDay.getWorkDate().atTime(shift.getBreakStartTime()).atZone(ZONE).toInstant();
            var breakEnd = workDay.getWorkDate().atTime(shift.getBreakEndTime()).atZone(ZONE).toInstant();
            var breakOverlap = Duration.between(
                    workStart.isAfter(breakStart) ? workStart : breakStart,
                    workEnd.isBefore(breakEnd) ? workEnd : breakEnd);
            if (breakOverlap.isPositive())
                workedDuration = workedDuration.minus(breakOverlap);
        }
        workDay.setWorkedMinutes((short) Math.max(0, workedDuration.toMinutes()));
    }

    private AttendanceResponse toAttendanceResponse(AttendancePlan plan) {
        var workDay = plan.workDay();
        var shift = workDay.getShift();
        var scheduleResponses = plan.schedules().stream().map(schedule -> {
            var event = schedule.getEvent();
            var eventResponse = event == null ? null
                    : new AttendanceResponse.EventResponse(
                            event.getEventTime(), event.getLatitude(), event.getLongitude());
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

    @Transactional(readOnly = true)
    public boolean hasAttendanceForProject(UUID projectId) {
        return attendanceEventRepository.existsByWorkScheduleWorkDayProjectId(projectId);
    }
}
