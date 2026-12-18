package me.giangnguyen.attendancetracker.user.dto;

import java.util.List;
import java.util.UUID;

public record SignupOptions(List<Option> managers, List<Option> positions) {
    public record Option(UUID id, String name, Short level) {}
}
