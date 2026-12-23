package me.giangnguyen.attendancetracker.request.dto;

import java.time.OffsetDateTime;

import java.util.UUID;

public record PendingApprovalResponse(UUID id, String code, String requester, String category,
                              OffsetDateTime startAt, OffsetDateTime endAt, String reason) {}
