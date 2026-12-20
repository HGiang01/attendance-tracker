package me.giangnguyen.attendancetracker.project.dto;

import jakarta.validation.constraints.AssertTrue;

import java.time.LocalTime;
import java.util.Set;

public interface ShiftRequest {
    String name();
    LocalTime startTime();
    LocalTime endTime();
    LocalTime breakStartTime();
    LocalTime breakEndTime();
    Set<Integer> workingDays();

    @AssertTrue
    default boolean isTimeRangeValid() {
        if (startTime() == null || endTime() == null || !endTime().isAfter(startTime())) {
            return false;
        }
        if (breakStartTime() == null || breakEndTime() == null) {
            return breakStartTime() == null && breakEndTime() == null;
        }
        return !breakStartTime().isBefore(startTime()) && breakEndTime().isAfter(breakStartTime())
                && !breakEndTime().isAfter(endTime());
    }
}
