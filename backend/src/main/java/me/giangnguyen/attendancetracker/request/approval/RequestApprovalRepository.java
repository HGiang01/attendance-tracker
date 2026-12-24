package me.giangnguyen.attendancetracker.request.approval;

import jakarta.persistence.LockModeType;
import me.giangnguyen.attendancetracker.request.dto.PendingApprovalResponse;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RequestApprovalRepository extends JpaRepository<RequestApproval, UUID> {
    @Query("""
            SELECT a.id, f.type, u.fullName, f.name, r.startAt, r.endAt, r.reason, r.evidenceUrls
            FROM RequestApproval a JOIN a.request r JOIN r.user u JOIN r.form f
            WHERE a.approver.id = :approver AND a.status = 'PENDING' AND r.status = 'PENDING'
            ORDER BY a.createdAt
            """)
    List<PendingApprovalResponse> findPendingApprovalsByApprover(@Param("approver") UUID approver);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT a FROM RequestApproval a JOIN FETCH a.request r
            WHERE a.id = :id AND a.approver.id = :approver AND a.status = 'PENDING' AND r.status = 'PENDING'
            """)
    Optional<RequestApproval> findPendingApprovalForDecision(
            @Param("id") UUID id,
            @Param("approver") UUID approver);
}
