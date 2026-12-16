package me.giangnguyen.attendancetracker.attendance;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AttendanceService {
    private final WorkDayRepository workDayRepository;

    @Transactional(readOnly = true)
    public boolean hasWorkDays(UUID projectId, UUID shiftId) {
        return workDayRepository.existsByProjectAndShift(projectId, shiftId);
    }
}
