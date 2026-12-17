package me.giangnguyen.attendancetracker.project.dto;

import jakarta.validation.constraints.AssertTrue;

import java.time.LocalDate;

public interface ProjectRequest {
    String name();
    String workMode();
    String location();
    LocalDate startDate();
    LocalDate endDate();

    @AssertTrue
    default boolean isDateRangeValid() {
        if (endDate() == null) {
            return "OFFICE".equals(workMode());
        }
        return startDate() == null || !endDate().isBefore(startDate());
    }
}
