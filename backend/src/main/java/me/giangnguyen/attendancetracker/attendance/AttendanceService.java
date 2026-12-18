package me.giangnguyen.attendancetracker.attendance;

import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceOfficeRequest;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceResponse;
import me.giangnguyen.attendancetracker.attendance.exception.InvalidWorkScheduleException;
import me.giangnguyen.attendancetracker.schedule.WorkScheduleRepository;
import me.giangnguyen.attendancetracker.user.User;
import me.giangnguyen.attendancetracker.user.UserService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AttendanceService {
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private final WorkDayRepository workDayRepository;
    private final WorkScheduleRepository workScheduleRepository;
    private final AttendanceEventRepository attendanceEventRepository;
    private final UserService userService;

    @Transactional(readOnly = true)
    @PreAuthorize("isAuthenticated()")
    public AttendanceResponse getToday(UUID userId) {
        User user = userService.getActiveUser(userId);
        WorkDay day = resolveWorkDay(user, LocalDate.now(ZONE));
        requireAttendance(user, day);
        return toResponse(day, getEvents(day));
    }

    @Transactional
    @PreAuthorize("isAuthenticated()")
    public AttendanceResponse recordAttendance(UUID userId, AttendanceOfficeRequest request) {
        // Serialize submissions for this user before assigning the next sequence.
        User user = userService.lockActiveUser(userId);
        var now = OffsetDateTime.now(ZONE);

        WorkDay day = resolveWorkDay(user, now.toLocalDate());
        requireAttendance(user, day);
        var events = new ArrayList<>(getEvents(day));
        int next = events.isEmpty() ? 1 : events.getLast().getSeq() + 1;
        int limit = "FIELD".equals(day.getWorkMode()) ? 4 : 2;
        if (next > limit) {
            throw new InvalidWorkScheduleException();
        }

        var event = new AttendanceEvent();
        event.setWorkDay(saveIfNew(day));
        event.setSeq((short) next);
        event.setEventTime(now);
        event.setLatitude(request.latitude());
        event.setLongitude(request.longitude());
        events.add(attendanceEventRepository.save(event));
        return toResponse(day, events);
    }

    @Transactional
    public WorkDay getOrCreateWorkDay(User user, LocalDate date) {
        return saveIfNew(resolveWorkDay(user, date));
    }

    private WorkDay saveIfNew(WorkDay day) {
        return day.getId() == null ? workDayRepository.save(day) : day;
    }

    // Keep the assignment recorded at the first attendance event.
    private WorkDay resolveWorkDay(User user, LocalDate date) {
        return workDayRepository.findByUserIdAndWorkDate(user.getId(), date)
                .orElseGet(() -> resolveAssignment(user, date));
    }

    private WorkDay resolveAssignment(User user, LocalDate date) {
        var schedules = workScheduleRepository.findAllByUserIdAndWorkDateAndRequestStatus(
                user.getId(), date, "APPROVED");
        WorkDay day = new WorkDay();
        day.setUser(user);
        day.setWorkDate(date);
        // Overtime supplements the regular shift. Leave and conflicting assignments block attendance.
        var assignments = schedules.stream()
                .map(schedule -> schedule.getRequest())
                .filter(request -> !"OVERTIME".equals(request.getRequestTypeCode()))
                .toList();
        if (assignments.isEmpty()) {
            day.setWorkMode(user.getDefaultWorkMode());
            day.setProject(user.getDefaultProject());
            day.setShift(user.getDefaultShift());
            return day;
        }

        var request = assignments.getFirst();
        if (assignments.size() > 1 || !isWorkMode(request.getRequestTypeCode())) {
            throw new InvalidWorkScheduleException();
        }

        var shift = request.getShift() != null ? request.getShift() : user.getDefaultShift();
        var project = request.getProject();
        if (project == null && shift != null) {
            project = shift.getProject();
        }
        if (project != null && shift != null && shift.getProject() != null
                && !Objects.equals(project.getId(), shift.getProject().getId())) {
            throw new InvalidWorkScheduleException();
        }
        day.setWorkMode(request.getRequestTypeCode());
        day.setProject(project != null ? project : user.getDefaultProject());
        day.setShift(shift);
        return day;
    }

    private boolean isWorkMode(String mode) {
        return "FIELD".equals(mode) || "BUSINESS_TRIP".equals(mode) || "OFFICE".equals(mode);
    }

    private void requireAttendance(User user, WorkDay day) {
        if (!Boolean.TRUE.equals(user.getIsAttendanceRequired()) || !isWorkMode(day.getWorkMode())
                || day.getProject() == null || day.getShift() == null) {
            throw new InvalidWorkScheduleException();
        }
    }

    private List<AttendanceEvent> getEvents(WorkDay day) {
        return day.getId() == null ? List.of() : attendanceEventRepository.findByWorkDayIdOrderBySeq(day.getId());
    }

    private AttendanceResponse toResponse(WorkDay day, List<AttendanceEvent> events) {
        var shift = day.getShift();
        var entries = events.stream()
                .map(event -> new AttendanceResponse.EventResponse(event.getSeq(), event.getEventTime(),
                        event.getLatitude(), event.getLongitude()))
                .toList();
        return new AttendanceResponse(day.getWorkDate(), day.getWorkMode(), day.getProject().getName(),
                shift.getName(), shift.getStartTime(), shift.getEndTime(),
                shift.getBreakStartTime(), shift.getBreakEndTime(), entries);
    }

    @Transactional(readOnly = true)
    public boolean hasAttendanceForProject(UUID projectId) {
        return workDayRepository.existsByProjectId(projectId);
    }
}
