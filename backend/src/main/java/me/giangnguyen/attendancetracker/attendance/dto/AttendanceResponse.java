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
        List<Integer> workingDays,
        LocalTime start,
        LocalTime end,
        LocalTime breakStartTime,
        LocalTime breakEndTime,
        String status,
        short workedMinutes,
        List<ScheduleResponse> schedules
) {
    /** expectedTime includes approved absences and is null when they cover the whole punch pair. */
    public record ScheduleResponse(String workMode, String eventType, OffsetDateTime scheduledTime,
                               OffsetDateTime expectedTime,
                               String status, EventResponse event) {
    }

    public record EventResponse(OffsetDateTime time, BigDecimal latitude, BigDecimal longitude, String photoUrl) {
    }
}
