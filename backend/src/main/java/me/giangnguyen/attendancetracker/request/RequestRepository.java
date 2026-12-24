package me.giangnguyen.attendancetracker.request;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RequestRepository extends JpaRepository<Request, UUID> {
    @Query("""
            select r from Request r join fetch r.form t
            where r.user.id = :userId and r.startAt < :until and r.endAt > :since
              and r.status = 'APPROVED' and t.type in (LEAVE, FIELD, BUSINESS_TRIP)
            order by r.startAt, r.id
            """)
    List<Request> findApprovedRequests(
            @Param("userId") UUID userId,
            @Param("since") OffsetDateTime since,
            @Param("until") OffsetDateTime until);

    default Optional<Request> findApprovedRequestForDate(UUID userId, LocalDate date) {
        var start = date.atStartOfDay(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));
        return findApprovedRequests(userId, start.toOffsetDateTime(), start.plusDays(1).toOffsetDateTime())
                .stream().findFirst();
    }

    @Query("""
            SELECT count(r) FROM Request r WHERE r.user.id = :userId AND r.form.id = :formId
              AND r.startAt >= :since AND r.startAt < :until AND r.status IN ('PENDING','APPROVED')
            """)
    long countRequestsByUserAndFormInPeriod(
            @Param("userId") UUID userId,
            @Param("formId") UUID formId,
            @Param("since") OffsetDateTime since,
            @Param("until") OffsetDateTime until);

    @Query("""
            SELECT r FROM Request r LEFT JOIN FETCH r.shift
            WHERE r.user.id = :userId AND r.form.id = :formId
              AND r.startAt < :until AND r.endAt > :since
              AND r.status IN ('PENDING', 'APPROVED')
            """)
    List<Request> findPendingAndApprovedRequestsByUserAndForm(
            @Param("userId") UUID userId,
            @Param("formId") UUID formId,
            @Param("since") OffsetDateTime since,
            @Param("until") OffsetDateTime until);

    @NativeQuery("""
            SELECT EXISTS (SELECT FROM requests r JOIN form f ON f.id = r.form_id
                WHERE r.user_id = :userId AND r.status IN ('PENDING','APPROVED')
                AND CAST(r.start_at AT TIME ZONE 'Asia/Ho_Chi_Minh' AS date) <= :endDate
                AND CAST(r.end_at AT TIME ZONE 'Asia/Ho_Chi_Minh' AS date) >= :startDate
                AND ((:type <> 'OVERTIME' AND f.type IN ('LEAVE','FIELD','BUSINESS_TRIP'))
                  OR (:type IN ('OVERTIME','BUSINESS_TRIP') AND f.type IN ('OVERTIME','BUSINESS_TRIP'))))
            """)
    boolean hasScheduleConflict(
            @Param("userId") UUID userId,
            @Param("type") String type,
            @Param("startDate") LocalDate start,
            @Param("endDate") LocalDate end);
}
