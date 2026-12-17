package me.giangnguyen.attendancetracker.project.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record ProjectResponse(
        UUID id, String name, String workMode, String location, LocalDate startDate, LocalDate endDate, List<ShiftResponse> shifts
) {
}
