package me.giangnguyen.attendancetracker.project.dto;

import jakarta.validation.constraints.AssertTrue;

import java.time.LocalDate;

public interface ProjectRequest {
    String name();
    String location();
    LocalDate startDate();
    LocalDate endDate();

    @AssertTrue
    default boolean isDateRangeValid() {
        return endDate() == null || startDate() == null || !endDate().isBefore(startDate());
    }
}
