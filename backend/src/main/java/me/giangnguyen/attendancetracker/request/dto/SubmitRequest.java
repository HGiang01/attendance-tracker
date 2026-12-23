package me.giangnguyen.attendancetracker.request.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record SubmitRequest(@NotNull @Valid RequestDraft draft, @NotNull UUID approverId) {}
