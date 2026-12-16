package me.giangnguyen.attendancetracker.project.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record ProjectRequest(
        @NotBlank String name,
        @NotBlank String location,
        @NotNull LocalDate startDate,
        LocalDate endDate,
        @Valid ShiftRequest shift,
        List<@NotNull UUID> shiftIds
) {
    public ProjectRequest {
        if (shiftIds == null) shiftIds = List.of();
    }

    @AssertTrue
    public boolean isShiftSelectionValid() {
        return (shift != null || !shiftIds.isEmpty()) && shiftIds.stream().distinct().count() == shiftIds.size();
    }

    @AssertTrue
    public boolean isDateRangeValid() {
        if (endDate == null) {
            return shift == null || "OFFICE".equals(shift.workMode());
        }
        return startDate == null || !endDate.isBefore(startDate);
    }
}
