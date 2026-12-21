package me.giangnguyen.attendancetracker.attendance;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceOfficeRequest;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceMonthResponse;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceMonthSummaryResponse;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceResponse;

@RestController
@RequestMapping("/api/v1/attendance")
@RequiredArgsConstructor
public class AttendanceController {
    private final AttendanceService attendanceService;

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
            @Valid @RequestBody AttendanceOfficeRequest request
    ) {
        return ResponseEntity.ok(attendanceService.recordAttendance(userId, request));
    }
}
