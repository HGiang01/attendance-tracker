package me.giangnguyen.attendancetracker.request.limit;

import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.form.FormService;
import me.giangnguyen.attendancetracker.form.type.FormType;
import me.giangnguyen.attendancetracker.form.type.LimitPeriod;
import me.giangnguyen.attendancetracker.form.type.LimitUnit;
import me.giangnguyen.attendancetracker.project.shift.ShiftService;
import me.giangnguyen.attendancetracker.project.shift.Shift;
import me.giangnguyen.attendancetracker.request.Request;
import me.giangnguyen.attendancetracker.request.RequestDuration;
import me.giangnguyen.attendancetracker.request.RequestRepository;
import me.giangnguyen.attendancetracker.request.dto.RequestLimitQuery;
import me.giangnguyen.attendancetracker.request.dto.RequestLimitResponse;
import me.giangnguyen.attendancetracker.user.UserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import static me.giangnguyen.attendancetracker.request.RequestDuration.VIETNAM;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RequestLimitService {
    private static final Comparator<Request> BY_APPROVAL = Comparator
            .comparing(Request::getClosedAt, Comparator.nullsFirst(Comparator.naturalOrder()))
            .thenComparing(Request::getId);

    private final RequestRepository requestRepository;
    private final FormService formService;
    private final UserService userService;
    private final ShiftService shiftService;

    public RequestLimitResponse getLimit(UUID userId, RequestLimitQuery query) {
        var user = userService.getActiveUser(userId);
        var form = formService.forSubmission(query.formId(), false);
        var policy = formService.getPolicy(form.getId());
        var info = new RequestLimitResponse(policy, null, null, null, false);
        if (policy == null || policy.limitValue() == null || policy.limitUnit() == null
                || policy.limitPeriod() == null || policy.limitPeriod() == LimitPeriod.BY_AGREEMENT
                || query.startAt() == null || query.endAt() == null) {
            return info;
        }

        var start = local(RequestDuration.periodStart(form.getType(), query.startAt()));
        var end = local(RequestDuration.periodEnd(form.getType(), query.endAt()));
        if (!end.isAfter(start)) {
            return info;
        }
        var period = policy.limitPeriod();
        var first = periodStart(start.toLocalDate(), period);
        if (policy.limitUnit() == LimitUnit.COUNT) {
            long count = requestRepository.countRequestsByUserAndFormInPeriod(userId, form.getId(),
                    first.atStartOfDay(VIETNAM).toOffsetDateTime(),
                    nextPeriod(first, period).atStartOfDay(VIETNAM).toOffsetDateTime());
            var used = BigDecimal.valueOf(count);
            return new RequestLimitResponse(policy, first, used, BigDecimal.ONE,
                    used.add(BigDecimal.ONE).compareTo(policy.limitValue()) > 0);
        }

        var shift = user.getDefaultShift();
        if (form.getType() == FormType.FIELD || form.getType() == FormType.BUSINESS_TRIP) {
            if (query.projectId() == null || query.shiftId() == null) {
                return info;
            }
            shift = shiftService.getRequestShift(query.projectId(), query.shiftId());
        }

        boolean event = period == LimitPeriod.PER_EVENT;
        var last = event ? first : periodStart(end.minusNanos(1).toLocalDate(), period);
        List<Request> history = event ? List.of() : requestRepository.findPendingAndApprovedRequestsByUserAndForm(
                userId, form.getId(), first.atStartOfDay(VIETNAM).toOffsetDateTime(),
                nextPeriod(last, period).atStartOfDay(VIETNAM).toOffsetDateTime());

        for (var date = first; !date.isAfter(last); date = nextPeriod(date, period)) {
            var from = date.atStartOfDay();
            var until = event ? end : nextPeriod(date, period).atStartOfDay();
            var requested = amount(start, end, from, until, form.getType(), shift, policy.limitUnit());
            if (requested.signum() <= 0) {
                continue;
            }

            var used = BigDecimal.ZERO;
            for (var request : history) {
                var previousShift = request.getShift() == null ? user.getDefaultShift() : request.getShift();
                used = used.add(amount(local(request.getStartAt()), local(request.getEndAt()),
                        from, until, form.getType(), previousShift, policy.limitUnit()));
            }
            if (used.add(requested).setScale(8, RoundingMode.HALF_UP).compareTo(policy.limitValue()) > 0) {
                return new RequestLimitResponse(policy, date, used, requested, true);
            }
        }
        return info;
    }

    /** Minutes of an approved leave on this date that fit the form's limit. Requests approved first use it first. */
    public int getPaidMinutes(Request leave, LocalDate date) {
        var shift = leave.getUser().getDefaultShift();
        var start = local(leave.getStartAt());
        var end = local(leave.getEndAt());
        var dayStart = date.atStartOfDay();
        int requested = amount(start, end, dayStart, dayStart.plusDays(1), FormType.LEAVE, shift, LimitUnit.MINUTE).intValue();
        var policy = formService.getPolicy(leave.getForm().getId());
        if (policy == null || policy.limitValue() == null || policy.limitUnit() == null
                || policy.limitPeriod() == null || policy.limitPeriod() == LimitPeriod.BY_AGREEMENT) {
            return requested;
        }

        var unit = policy.limitUnit();
        var period = policy.limitPeriod();
        boolean event = period == LimitPeriod.PER_EVENT;
        // A request counts once, in the period where it starts.
        var first = periodStart(unit == LimitUnit.COUNT ? start.toLocalDate() : date, period);
        var from = first.atStartOfDay();
        var until = nextPeriod(first, period).atStartOfDay();
        List<Request> earlier = event ? List.of() : requestRepository.findPendingAndApprovedRequestsByUserAndForm(
                        leave.getUser().getId(), leave.getForm().getId(),
                        from.atZone(VIETNAM).toOffsetDateTime(), until.atZone(VIETNAM).toOffsetDateTime()).stream()
                .filter(request -> "APPROVED".equals(request.getStatus()) && BY_APPROVAL.compare(request, leave) < 0)
                .toList();
        if (unit == LimitUnit.COUNT) {
            long count = earlier.stream().filter(request -> !local(request.getStartAt()).isBefore(from)).count();
            return BigDecimal.valueOf(count + 1).compareTo(policy.limitValue()) <= 0 ? requested : 0;
        }

        var used = amount(start, end, event ? start : from, dayStart, FormType.LEAVE, shift, unit);
        for (var request : earlier) {
            used = used.add(amount(local(request.getStartAt()), local(request.getEndAt()),
                    from, until, FormType.LEAVE, shift, unit));
        }
        long remaining = policy.limitValue().subtract(used).multiply(BigDecimal.valueOf(unitSeconds(unit, shift)))
                .divide(BigDecimal.valueOf(60), 0, RoundingMode.HALF_UP).longValue();
        return (int) Math.clamp(remaining, 0, requested);
    }

    private LocalDateTime local(OffsetDateTime time) {
        return time.atZoneSameInstant(VIETNAM).toLocalDateTime();
    }

    private LocalDate periodStart(LocalDate date, LimitPeriod period) {
        return switch (period) {
            case PER_WEEK -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case PER_MONTH -> date.withDayOfMonth(1);
            case PER_YEAR -> date.withDayOfYear(1);
            case PER_5_YEARS -> date.withDayOfYear(1).minusYears(date.getYear() % 5);
            default -> date;
        };
    }

    private LocalDate nextPeriod(LocalDate date, LimitPeriod period) {
        return switch (period) {
            case PER_WEEK -> date.plusWeeks(1);
            case PER_MONTH -> date.plusMonths(1);
            case PER_YEAR -> date.plusYears(1);
            case PER_5_YEARS -> date.plusYears(5);
            default -> date.plusDays(1);
        };
    }

    private BigDecimal amount(LocalDateTime start, LocalDateTime end, LocalDateTime from, LocalDateTime until,
                              FormType type, Shift shift, LimitUnit unit) {
        var left = start.isBefore(from) ? from : start;
        var right = end.isAfter(until) ? until : end;
        if (!right.isAfter(left)) {
            return BigDecimal.ZERO;
        }
        if (shift == null && (unit == LimitUnit.DAY || type != FormType.OVERTIME)) {
            return BigDecimal.ZERO;
        }
        long divisor = unitSeconds(unit, shift);
        if (divisor <= 0) {
            return BigDecimal.ZERO;
        }
        return BigDecimal.valueOf(RequestDuration.seconds(left, right, type, shift))
                .divide(BigDecimal.valueOf(divisor), 12, RoundingMode.HALF_UP);
    }

    private long unitSeconds(LimitUnit unit, Shift shift) {
        return switch (unit) {
            case MINUTE -> 60;
            case HOUR -> 3600;
            case DAY -> shiftSeconds(shift);
            case COUNT -> throw new IllegalStateException();
        };
    }

    private long shiftSeconds(Shift shift) {
        long seconds = Duration.between(shift.getStartTime(), shift.getEndTime()).getSeconds();
        if (shift.getBreakStartTime() != null && shift.getBreakEndTime() != null) {
            seconds -= Duration.between(shift.getBreakStartTime(), shift.getBreakEndTime()).getSeconds();
        }
        return seconds;
    }
}
