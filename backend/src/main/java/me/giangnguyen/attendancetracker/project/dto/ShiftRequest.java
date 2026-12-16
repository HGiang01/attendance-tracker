package me.giangnguyen.attendancetracker.project.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.time.LocalTime;

public record ShiftRequest(
        @NotBlank String name,
        @NotNull @Pattern(regexp = "OFFICE|FIELD|BUSINESS_TRIP") String workMode,
        @NotNull LocalTime startTime,
        @NotNull LocalTime endTime,
        LocalTime breakStartTime,
        LocalTime breakEndTime
) {
    @AssertTrue
    public boolean isTimeRangeValid() {
        if (startTime == null || endTime == null || !endTime.isAfter(startTime)) {
            return false;
        }
        if (breakStartTime == null || breakEndTime == null) {
            return breakStartTime == null && breakEndTime == null;
        }
        return !breakStartTime.isBefore(startTime) && breakEndTime.isAfter(breakStartTime)
                && !breakEndTime.isAfter(endTime);
    }
}
