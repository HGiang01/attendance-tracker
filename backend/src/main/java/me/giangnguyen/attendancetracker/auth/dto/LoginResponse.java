package me.giangnguyen.attendancetracker.auth.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;

public record LoginResponse(@JsonProperty("access_token") String accessToken,
                            @JsonIgnore String refreshToken) {
}
