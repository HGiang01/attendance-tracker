package me.giangnguyen.attendancetracker.workflow.approval;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ApprovalWorkflowRepository extends JpaRepository<ApprovalWorkflow, UUID> {
    Optional<ApprovalWorkflow> findByFormIdAndIsActiveTrue(UUID formId);
}
