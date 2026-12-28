package me.giangnguyen.attendancetracker.request;

import me.giangnguyen.attendancetracker.form.type.FormType;
import me.giangnguyen.attendancetracker.project.shift.Shift;
import me.giangnguyen.attendancetracker.request.dto.RequestPreviewRequest;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;

public final class RequestDuration {
    public static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");

    private RequestDuration() {}

    /** Leave and assignments count calendar days, so the time of day never changes their length. */
    public static boolean usesWholeDays(FormType type) {
        return type == FormType.LEAVE || type == FormType.FIELD || type == FormType.BUSINESS_TRIP;
    }

    /** Midnight at the start of the first day for whole-day types, otherwise the given time. */
    public static OffsetDateTime periodStart(FormType type, OffsetDateTime startAt) {
        return usesWholeDays(type)
                ? startAt.atZoneSameInstant(VIETNAM).toLocalDate().atStartOfDay(VIETNAM).toOffsetDateTime()
                : startAt;
    }

    /** Midnight after the last day for whole-day types, otherwise the given time. */
    public static OffsetDateTime periodEnd(FormType type, OffsetDateTime endAt) {
        return usesWholeDays(type)
                ? endAt.minusNanos(1).atZoneSameInstant(VIETNAM).toLocalDate().plusDays(1)
                        .atStartOfDay(VIETNAM).toOffsetDateTime()
                : endAt;
    }

    static BigDecimal elapsedHours(RequestPreviewRequest draft) {
        Duration elapsed = Duration.between(draft.startAt(), draft.endAt());
        return BigDecimal.valueOf(elapsed.getSeconds()).add(BigDecimal.valueOf(elapsed.getNano(), 9))
                .divide(BigDecimal.valueOf(3600), 6, RoundingMode.HALF_UP);
    }

    public static long seconds(LocalDateTime start, LocalDateTime end, FormType type, Shift shift) {
        long seconds = 0;
        if (type == FormType.OVERTIME) {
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
        return seconds;
    }

    private static long overlap(LocalDateTime start, LocalDateTime end, LocalDateTime from, LocalDateTime to) {
        var left = start.isAfter(from) ? start : from;
        var right = end.isBefore(to) ? end : to;
        return Math.max(0, Duration.between(left, right).getSeconds());
    }
}
