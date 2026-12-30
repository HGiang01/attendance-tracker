package me.giangnguyen.attendancetracker.user.dto;

import java.util.UUID;

/** The user count includes pending and locked accounts, which also keep a position from being deleted. */
public record PositionResponse(UUID id, String name, Short level, long userCount) {}
