package me.giangnguyen.attendancetracker.form.dto;

import me.giangnguyen.attendancetracker.form.type.FormType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateFormRequest(
        @NotNull FormType type,
        @NotBlank @Size(max = 255) String name,
        @Valid FormPolicyRequest policy
) {}
