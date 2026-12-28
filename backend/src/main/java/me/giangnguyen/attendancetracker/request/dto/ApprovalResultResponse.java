package me.giangnguyen.attendancetracker.request.dto;

import java.time.LocalDate;
import java.util.List;

/** Lists the days an approved assignment left unchanged because the employee had already punched. */
public record ApprovalResultResponse(List<LocalDate> unchangedDates) {}
