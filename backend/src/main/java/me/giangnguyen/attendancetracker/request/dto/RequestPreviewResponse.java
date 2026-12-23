package me.giangnguyen.attendancetracker.request.dto;

import java.math.BigDecimal;
import java.util.List;

public record RequestPreviewResponse(int approvalLevel, BigDecimal hours, List<ApproverResponse> approvers) {}
