package me.giangnguyen.attendancetracker.workflow.step;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import me.giangnguyen.attendancetracker.workflow.approval.ApprovalWorkflow;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@Entity
@Table(name = "approval_steps")
public class ApprovalStep {
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(name = "id", nullable = false)
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    @JoinColumn(name = "workflow_id", nullable = false)
    private ApprovalWorkflow approvalWorkflow;

    @NotNull
    @Column(name = "step_order", nullable = false)
    private Short stepOrder;

    @NotNull
    @Column(name = "step_type", nullable = false)
    private String stepType;

    @Column(name = "compare_operator")
    private String compareOperator;

    private java.math.BigDecimal threshold;

    @NotNull
    @Column(name = "approval_level", nullable = false)
    private Short approvalLevel;

    @ColumnDefault("now()")
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    @ColumnDefault("now()")
    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime updatedAt;


}
