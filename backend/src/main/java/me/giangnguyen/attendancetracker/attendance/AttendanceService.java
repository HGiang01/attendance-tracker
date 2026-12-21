package me.giangnguyen.attendancetracker.attendance;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.attendance.day.WorkDay;
import me.giangnguyen.attendancetracker.attendance.day.WorkDayRepository;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceOfficeRequest;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceMonthResponse;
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
        var lateDeadline = scheduledTime.plusMinutes(punchWindowMinutes);

        if (punchTime.isBefore(onTimeStart)) {
            return "EARLY";
        }

        if (!punchTime.isAfter(scheduledTime)) {
            return "ON_TIME";
        }

        if (!punchTime.isAfter(lateDeadline)) {
            return "LATE";
        }

        return "MISSED";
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
