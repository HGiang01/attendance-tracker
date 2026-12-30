package me.giangnguyen.attendancetracker.request.type;

import java.util.UUID;

public record PendingApprovalCount(UUID approverId, long count) {}
