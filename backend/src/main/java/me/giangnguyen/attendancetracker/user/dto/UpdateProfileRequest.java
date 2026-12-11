package me.giangnguyen.attendancetracker.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
        @Size(max = 255) @Pattern(regexp = "(?sU).*\\S.*") String fullName,
        @Email @Size(max = 254) @Pattern(regexp = ".+") String email,
        @Size(max = 32) @Pattern(regexp = "[0-9]+") String citizenId,
        @Size(max = 32) @Pattern(regexp = "\\s*(?:\\+?[0-9][0-9(). -]*)?") String phoneNumber
) {
}
