package me.giangnguyen.attendancetracker.form.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateFormRequest(
        @NotBlank @Pattern(regexp = "LEAVE|LATE_EARLY|ATTENDANCE_ADJUSTMENT|BUSINESS_TRIP|FIELD|OVERTIME") String code,
        @NotBlank @Size(max = 255) String name,
        @Size(max = 255) String subName
) {}
