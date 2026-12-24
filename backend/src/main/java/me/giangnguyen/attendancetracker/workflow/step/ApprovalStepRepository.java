package me.giangnguyen.attendancetracker.workflow.step;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ApprovalStepRepository extends JpaRepository<ApprovalStep, UUID> {
    List<ApprovalStep> findByApprovalWorkflowIdOrderByStepOrder(UUID workflowId);
}
