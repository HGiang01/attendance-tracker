package me.giangnguyen.attendancetracker.request;

import me.giangnguyen.attendancetracker.common.type.StoredFileMonth;
import me.giangnguyen.attendancetracker.project.Project;
import me.giangnguyen.attendancetracker.request.type.MonthRequestCount;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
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
            SELECT r FROM Request r JOIN FETCH r.form LEFT JOIN FETCH r.project
            WHERE r.user.id = :userId
            ORDER BY r.createdAt DESC, r.id
            """)
    List<Request> findSentRequestsByUser(@Param("userId") UUID userId);

    // Level 2 sees a request only after every level 1 approver has decided.
    @Query("""
            SELECT r FROM Request r
            JOIN FETCH r.user u JOIN FETCH u.position JOIN FETCH r.form LEFT JOIN FETCH r.project
            WHERE r.status = 'PENDING' AND EXISTS (
                SELECT a.id FROM RequestApproval a
                WHERE a.request = r AND a.approver.id = :approver AND a.status = 'PENDING'
                  AND NOT EXISTS (
                      SELECT earlier.id FROM RequestApproval earlier
                      WHERE earlier.request = r AND earlier.status = 'PENDING'
                        AND earlier.step.approvalLevel < a.step.approvalLevel))
            ORDER BY r.createdAt, r.id
            """)
    List<Request> findRequestsAwaitingApprover(@Param("approver") UUID approver);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Request r WHERE r.id = :id AND r.status = 'PENDING'")
    Optional<Request> findPendingRequestForUpdate(@Param("id") UUID id);

    // Whole-day requests end at midnight after their last day, so an end exactly at :until is inside the period.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Request r WHERE r.endAt > :since AND r.endAt <= :until ORDER BY r.id")
    List<Request> findRequestsEndingInPeriodForUpdate(
            @Param("since") OffsetDateTime since,
            @Param("until") OffsetDateTime until);

    @NativeQuery("""
            SELECT count(*) AS requests,
                   count(*) FILTER (WHERE r.status = 'PENDING') AS pending_requests,
                   coalesce(sum(cardinality(r.attachment_keys)), 0) AS files,
                   (SELECT count(*) FROM request_approvals a JOIN requests ended ON ended.id = a.request_id
                    WHERE ended.end_at > :since AND ended.end_at <= :until) AS approvals
            FROM requests r WHERE r.end_at > :since AND r.end_at <= :until
            """)
    MonthRequestCount countRequestsEndingInPeriod(
            @Param("since") OffsetDateTime since,
            @Param("until") OffsetDateTime until);

    @NativeQuery("""
            SELECT unnest(attachment_keys) AS object_key,
                   to_char((end_at - INTERVAL '1 microsecond') AT TIME ZONE 'Asia/Ho_Chi_Minh', 'YYYY-MM') AS month
            FROM requests
            """)
    List<StoredFileMonth> findAttachmentMonths();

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

    @Query("""
            SELECT r FROM Request r JOIN FETCH r.form f
            WHERE r.user.id = :userId AND r.status = 'APPROVED'
              AND f.type IN ('LEAVE', 'LATE_EARLY', 'ATTENDANCE_ADJUSTMENT')
              AND r.startAt < :until AND r.endAt > :since
            ORDER BY r.startAt
            """)
    List<Request> findApprovedTimeCreditsByUser(
            @Param("userId") UUID userId,
            @Param("since") OffsetDateTime since,
            @Param("until") OffsetDateTime until);

    @Query("""
            SELECT p FROM Request r JOIN r.project p
            WHERE r.user.id = :userId AND r.status = 'APPROVED' AND r.form.type = 'OVERTIME'
              AND r.startAt >= :since AND r.startAt < :until
            """)
    List<Project> findApprovedOvertimeProjects(
            @Param("userId") UUID userId,
            @Param("since") OffsetDateTime since,
            @Param("until") OffsetDateTime until);

    @NativeQuery("""
            SELECT EXISTS (SELECT FROM requests r JOIN form f ON f.id = r.form_id
                WHERE r.user_id = :userId AND r.status IN ('PENDING','APPROVED')
                AND CAST(r.start_at AT TIME ZONE 'Asia/Ho_Chi_Minh' AS date) <= :endDate
                -- Whole-day requests end at midnight after their last day.
                AND CAST((r.end_at - INTERVAL '1 microsecond') AT TIME ZONE 'Asia/Ho_Chi_Minh' AS date) >= :startDate
                AND ((:type = 'LATE_EARLY' AND f.type = 'LATE_EARLY')
                  OR (:type NOT IN ('OVERTIME','LATE_EARLY') AND f.type IN ('LEAVE','FIELD','BUSINESS_TRIP'))
                  OR (:type IN ('OVERTIME','BUSINESS_TRIP') AND f.type IN ('OVERTIME','BUSINESS_TRIP'))))
            """)
    boolean hasScheduleConflict(
            @Param("userId") UUID userId,
            @Param("type") String type,
            @Param("startDate") LocalDate start,
            @Param("endDate") LocalDate end);
}
