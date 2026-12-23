package me.giangnguyen.attendancetracker.workflow.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record WorkflowRule(
        @NotNull @Pattern(regexp = "DURATION|COUNT|LEVEL") String stepType,
        @Pattern(regexp = "<=|<|=|>|>=") String compareOperator,
        @PositiveOrZero @Digits(integer = 8, fraction = 6) BigDecimal threshold,
        @Min(1) @Max(2) int approvalLevel) {}
