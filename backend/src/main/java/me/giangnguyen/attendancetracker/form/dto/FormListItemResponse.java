package me.giangnguyen.attendancetracker.form.dto;

import java.util.UUID;

public record FormListItemResponse(
        UUID id,
        String type,
        String name,
        boolean configured
) {}
