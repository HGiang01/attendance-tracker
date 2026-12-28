package me.giangnguyen.attendancetracker.project.shift;

import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.project.exception.InvalidShiftSelectionException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ShiftService {
    private final ShiftRepository shiftRepository;

    @Transactional(readOnly = true)
    public Shift getRequestShift(UUID projectId, UUID shiftId) {
        return shiftRepository.findByIdAndProjectId(shiftId, projectId)
                .orElseThrow(InvalidShiftSelectionException::new);
    }

    @Transactional(readOnly = true)
    public Shift getFirstShift(UUID projectId) {
        return shiftRepository.findFirstByProjectIdOrderByStartTimeAscIdAsc(projectId)
                .orElseThrow(InvalidShiftSelectionException::new);
    }
}
