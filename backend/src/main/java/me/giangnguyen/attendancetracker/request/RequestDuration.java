package me.giangnguyen.attendancetracker.request;

import me.giangnguyen.attendancetracker.project.Shift;
import me.giangnguyen.attendancetracker.request.dto.RequestDraft;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;

final class RequestDuration {
    static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");

    private RequestDuration() {}

    static BigDecimal hours(RequestDraft draft, String code, Shift shift) {
        var start = draft.startAt().atZoneSameInstant(VIETNAM).toLocalDateTime();
        var end = draft.endAt().atZoneSameInstant(VIETNAM).toLocalDateTime();
        long seconds = 0;
        if ("OVERTIME".equals(code)) {
            seconds = Duration.between(start, end).getSeconds();
        } else {
            for (var day = start.toLocalDate(); !day.isAfter(end.toLocalDate()); day = day.plusDays(1)) {
                if (!shift.getWorkingDays().contains(day.getDayOfWeek().getValue())) {
                    continue;
                }
                seconds += overlap(start, end, day.atTime(shift.getStartTime()), day.atTime(shift.getEndTime()));
                if (shift.getBreakStartTime() != null && shift.getBreakEndTime() != null) {
                    seconds -= overlap(start, end, day.atTime(shift.getBreakStartTime()), day.atTime(shift.getBreakEndTime()));
                }
            }
        }
        return BigDecimal.valueOf(seconds).divide(BigDecimal.valueOf(3600), 6, RoundingMode.HALF_UP);
    }

    private static long overlap(LocalDateTime start, LocalDateTime end, LocalDateTime from, LocalDateTime to) {
        var left = start.isAfter(from) ? start : from;
        var right = end.isBefore(to) ? end : to;
        return Math.max(0, Duration.between(left, right).getSeconds());
    }
}
