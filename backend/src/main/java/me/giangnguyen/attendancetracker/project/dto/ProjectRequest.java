package me.giangnguyen.attendancetracker.project.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record ProjectRequest(
        @NotBlank String name,
        @NotBlank String location,
        @NotNull LocalDate startDate,
        LocalDate endDate,
        @NotNull @Valid ShiftRequest shift
) {
    @AssertTrue
    public boolean isDateRangeValid() {
        if (endDate == null) {
            return shift != null && "OFFICE".equals(shift.workMode());
        }
        return startDate == null || !endDate.isBefore(startDate);
    }
}
