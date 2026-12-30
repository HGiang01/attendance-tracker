package me.giangnguyen.attendancetracker.audit.dto;

import me.giangnguyen.attendancetracker.audit.type.AuditAction;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

public record AuditLogResponse(
        UUID id,
        OffsetDateTime createdAt,
        String actorName,
        AuditAction action,
        String targetName,
        Map<String, String> oldValues,
        Map<String, String> newValues
) {}
