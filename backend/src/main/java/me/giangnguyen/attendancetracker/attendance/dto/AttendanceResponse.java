package me.giangnguyen.attendancetracker.attendance.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;

public record AttendanceResponse(
        LocalDate date,
        String workMode,
        String project,
        String shift,
        LocalTime start,
        LocalTime end,
        LocalTime breakStartTime,
        LocalTime breakEndTime,
        List<EventResponse> events
) {
    public record EventResponse(short seq, OffsetDateTime time, BigDecimal latitude, BigDecimal longitude) {
    }
}
