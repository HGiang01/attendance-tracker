package me.giangnguyen.attendancetracker.workflow.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.util.List;
import java.util.UUID;

public record UpdateWorkflowRequest(
        UUID workflowId,
        @NotBlank @Size(max = 255) String name,
        @NotEmpty @Size(max = 1000) List<@Valid @NotNull WorkflowRule> rules) {}
