package me.giangnguyen.attendancetracker.request.approval;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface RequestApprovalRepository extends JpaRepository<RequestApproval, UUID> {
    @Query("""
            SELECT a FROM RequestApproval a JOIN FETCH a.approver JOIN FETCH a.step s
            WHERE a.request.id IN :requestIds
            ORDER BY s.approvalLevel, s.stepOrder
            """)
    List<RequestApproval> findApprovalsByRequests(@Param("requestIds") List<UUID> requestIds);
}
