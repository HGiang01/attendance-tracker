package me.giangnguyen.attendancetracker.request.dto;

import me.giangnguyen.attendancetracker.form.type.FormType;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record SentRequestResponse(
        UUID id,
        FormType type,
        String category,
        OffsetDateTime startAt,
        OffsetDateTime endAt,
        String reason,
        String project,
        String location,
        List<String> attachmentUrls,
        String status,
        List<RequestDecisionResponse> approvals,
        OffsetDateTime createdAt
) {}
