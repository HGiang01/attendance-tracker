package me.giangnguyen.attendancetracker.auth.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.util.UUID;

public record SignupRequest(
        @JsonProperty("full_name") @NotBlank String fullName,
        @NotBlank String password,
        @JsonProperty("citizen_id") @NotBlank @Pattern(regexp = "[0-9]{12}") String citizenId,
        @NotBlank @Email @Pattern(regexp = "[^@\\s]+@[^@\\s]+\\.[^@\\s]+") String email,
        @JsonProperty("phone_number") @Pattern(regexp = "(?:0|\\+84)[0-9]{9}") String phoneNumber,
        @JsonProperty("position_id") @NotNull UUID positionId,
        @JsonProperty("manager_id") UUID managerId,
        @JsonProperty("default_project_id") @NotNull UUID defaultProjectId,
        @JsonProperty("default_shift_id") @NotNull UUID defaultShiftId,
        @JsonProperty("default_work_mode") @NotNull WorkMode defaultWorkMode,
        @JsonProperty("consent_version") @NotNull Integer consentVersion
) {
    public SignupRequest {
        if (phoneNumber != null) {
            phoneNumber = phoneNumber.isBlank() ? null : phoneNumber.strip();
        }
    }

    public enum WorkMode { OFFICE, FIELD }
}
