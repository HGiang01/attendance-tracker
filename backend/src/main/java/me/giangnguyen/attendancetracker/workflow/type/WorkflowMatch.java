package me.giangnguyen.attendancetracker.workflow.type;

import java.math.BigDecimal;

import java.util.UUID;

public record WorkflowMatch(UUID stepId, int approvalLevel, BigDecimal hours) {}
