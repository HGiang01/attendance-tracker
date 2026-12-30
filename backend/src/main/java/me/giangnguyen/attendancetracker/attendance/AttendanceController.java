package me.giangnguyen.attendancetracker.attendance;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceRequest;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceMonthResponse;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceMonthSummaryResponse;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceResponse;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceMonthTotalsResponse;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceSettingsResponse;

@RestController
@RequestMapping("/api/v1/attendance")
@RequiredArgsConstructor
public class AttendanceController {
    private final AttendanceService attendanceService;

    @GetMapping("/settings")
    public ResponseEntity<AttendanceSettingsResponse> getSettings() {
        return ResponseEntity.ok(attendanceService.getSettings());
    }

    @GetMapping("/months/{month}")
    public ResponseEntity<AttendanceMonthTotalsResponse> getAllUsersAttendanceByMonth(
            @PathVariable("month") YearMonth month,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) List<LocalDate> dates,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) UUID projectId,
            @RequestParam(required = false) UUID userId
    ) {
        return ResponseEntity.ok(attendanceService.getAllUsersAttendanceByMonth(
                month, dates, from, to, projectId, userId));
    }

    @GetMapping("/months/{month}/export")
    public ResponseEntity<byte[]> exportAllUsersAttendanceByMonth(@PathVariable("month") YearMonth month) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(attendanceService.exportAllUsersAttendanceByMonth(month));
    }

    @GetMapping("/me/months/{month}")
    public ResponseEntity<AttendanceMonthResponse> getUserAttendanceByMonth(
            @AuthenticationPrincipal UUID userId,
            @PathVariable("month") YearMonth month
    ) {
        return ResponseEntity.ok(attendanceService.getUserAttendanceByMonth(userId, month));
    }

    @GetMapping("/me/months/{month}/summary")
    public ResponseEntity<AttendanceMonthSummaryResponse> getUserAttendanceSummaryByMonth(
            @AuthenticationPrincipal UUID userId,
            @PathVariable("month") YearMonth month
    ) {
        return ResponseEntity.ok(attendanceService.getUserAttendanceSummaryByMonth(userId, month));
    }

    @GetMapping("/me/days/{date}")
    public ResponseEntity<AttendanceResponse> getUserAttendance(
            @AuthenticationPrincipal UUID userId,
            @PathVariable("date") LocalDate date
    ) {
        return ResponseEntity.ok(attendanceService.getUserAttendanceByDate(userId, date));
    }

    @PostMapping("/me")
    public ResponseEntity<AttendanceResponse> recordAttendance(
            @AuthenticationPrincipal UUID userId,
            @Valid @ModelAttribute AttendanceRequest request,
            @RequestParam(name = "file", required = false) MultipartFile file
    ) {
        return ResponseEntity.ok(attendanceService.recordAttendance(userId, request, file));
    }
}
