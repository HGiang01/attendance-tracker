package me.giangnguyen.attendancetracker.project.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.time.LocalDate;
import java.util.List;

public record CreateProjectRequest(
        @NotBlank String name,
        @NotBlank @Pattern(regexp = "OFFICE|FIELD|BUSINESS_TRIP") String workMode,
        @NotBlank String location,
        @NotNull LocalDate startDate,
        LocalDate endDate,
        @NotEmpty List<@NotNull @Valid CreateShiftRequest> shifts
) implements ProjectRequest {
}
