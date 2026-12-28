package me.giangnguyen.attendancetracker.request.dto;

import me.giangnguyen.attendancetracker.form.type.FormType;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record PendingApprovalResponse(
        UUID id,
        FormType type,
        String requester,
        String position,
        String category,
        OffsetDateTime startAt,
        OffsetDateTime endAt,
        String reason,
        String project,
        String location,
        List<String> attachmentUrls,
        List<RequestDecisionResponse> approvals
) {}
