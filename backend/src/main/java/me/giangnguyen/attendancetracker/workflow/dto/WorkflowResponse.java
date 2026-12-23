package me.giangnguyen.attendancetracker.workflow.dto;

import java.util.List;
import java.util.UUID;

public record WorkflowResponse(UUID workflowId, String name, List<WorkflowRule> rules) {}
