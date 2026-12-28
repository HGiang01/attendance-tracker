package me.giangnguyen.attendancetracker.auth.dto;

import me.giangnguyen.attendancetracker.project.dto.ProjectOption;
import me.giangnguyen.attendancetracker.user.dto.SignupOptions.Option;

import java.util.List;

public record SignupOptionsResponse(List<Option> managers, List<Option> positions, List<ProjectOption> projects) {}
