package me.giangnguyen.attendancetracker.attendance;

import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.attendance.exception.InvalidWorkScheduleException;
import me.giangnguyen.attendancetracker.request.Request;
import me.giangnguyen.attendancetracker.schedule.WorkScheduleRepository;
import me.giangnguyen.attendancetracker.user.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AttendanceService {
    private final WorkDayRepository workDayRepository;
    private final WorkScheduleRepository workScheduleRepository;

    // Keep the original assignment on subsequent check-ins.
    @Transactional
    public WorkDay getOrCreateWorkDay(User user, LocalDate date) {
        var existing = workDayRepository.findByUserIdAndWorkDate(user.getId(), date);
        if (existing.isPresent()) {
            return existing.get();
        }

        WorkDay day = new WorkDay();
        day.setUser(user);
        day.setWorkDate(date);

        var schedule = workScheduleRepository.findByUserIdAndWorkDateAndRequestStatus(user.getId(), date, "APPROVED");
        if (schedule.isPresent()) {
            applyApprovedSchedule(day, schedule.get().getRequest());
        } else {
            day.setProject(user.getDefaultProject());
            day.setShift(user.getDefaultShift());
            day.setWorkMode(user.getDefaultWorkMode());
        }
        return workDayRepository.save(day);
    }

    private void applyApprovedSchedule(WorkDay day, Request request) {
        String type = request.getRequestTypeCode();
        if (!"FIELD".equals(type) && !"BUSINESS_TRIP".equals(type)) {
            throw new InvalidWorkScheduleException();
        }
        day.setProject(request.getProject());
        day.setShift(request.getShift());
        day.setWorkMode(type);
    }

    @Transactional(readOnly = true)
    public boolean hasAttendanceForProject(UUID projectId) {
        return workDayRepository.existsByProjectId(projectId);
    }
}
