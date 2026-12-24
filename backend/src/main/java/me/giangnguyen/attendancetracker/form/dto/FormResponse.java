package me.giangnguyen.attendancetracker.form.dto;

import java.util.UUID;

public record FormResponse(
        UUID id,
        String type,
        String name,
        boolean configured,
        String workflowName,
        FormPolicyResponse policy
) {}
