package me.giangnguyen.attendancetracker.form.dto;

import jakarta.validation.Valid;
import me.giangnguyen.attendancetracker.form.type.FormType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateFormRequest(
        @NotNull FormType type,
        @NotBlank @Size(max = 255) String name,
        @Valid FormPolicyRequest policy
) {}
