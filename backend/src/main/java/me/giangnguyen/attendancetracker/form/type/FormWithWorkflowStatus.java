package me.giangnguyen.attendancetracker.form.type;

import java.util.UUID;

public record FormWithWorkflowStatus(
        UUID id,
        String type,
        String name,
        boolean configured,
        String workflowName
) {}
