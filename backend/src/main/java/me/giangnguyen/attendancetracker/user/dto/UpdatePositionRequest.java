package me.giangnguyen.attendancetracker.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The level decides who approves requests, so it cannot change after creation. */
public record UpdatePositionRequest(@NotBlank @Size(max = 255) String name) {}
