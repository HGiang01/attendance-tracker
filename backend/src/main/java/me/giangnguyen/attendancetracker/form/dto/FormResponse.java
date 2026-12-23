package me.giangnguyen.attendancetracker.form.dto;

import java.util.UUID;

public record FormResponse(
        UUID id,
        String code,
        String name,
        String subName,
        boolean configured,
        String workflowName
) {}
