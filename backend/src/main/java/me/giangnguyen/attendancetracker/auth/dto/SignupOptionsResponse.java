package me.giangnguyen.attendancetracker.auth.dto;

import me.giangnguyen.attendancetracker.project.dto.SignupProject;
import me.giangnguyen.attendancetracker.user.dto.SignupOptions.Option;

import java.util.List;

public record SignupOptionsResponse(List<Option> managers, List<Option> positions, List<SignupProject> projects) {}
