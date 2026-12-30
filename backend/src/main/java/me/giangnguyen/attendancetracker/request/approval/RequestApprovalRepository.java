package me.giangnguyen.attendancetracker.request.approval;

import me.giangnguyen.attendancetracker.request.type.PendingApprovalCount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface RequestApprovalRepository extends JpaRepository<RequestApproval, UUID> {
    @Query("""
            SELECT a FROM RequestApproval a JOIN FETCH a.approver JOIN FETCH a.step s
            WHERE a.request.id IN :requestIds
            ORDER BY s.approvalLevel, s.stepOrder
            """)
    List<RequestApproval> findApprovalsByRequests(@Param("requestIds") List<UUID> requestIds);

    // A rejected request can leave approvals of other approvers pending, so its own status decides.
    @Query("""
            SELECT a.approver.id, count(DISTINCT a.request.id) FROM RequestApproval a
            WHERE a.approver.id IN :approverIds AND a.status = 'PENDING' AND a.request.status = 'PENDING'
            GROUP BY a.approver.id
            """)
    List<PendingApprovalCount> countPendingApprovalsByApprovers(@Param("approverIds") Collection<UUID> approverIds);

    @Modifying
    @Query("DELETE FROM RequestApproval a WHERE a.request.id IN :requestIds")
    int deleteApprovalsByRequests(@Param("requestIds") List<UUID> requestIds);
}
