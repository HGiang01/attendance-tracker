package me.giangnguyen.attendancetracker.attendance;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceOfficeRequest;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/attendance")
@RequiredArgsConstructor
public class AttendanceController {
    private final AttendanceService attendanceService;

    @GetMapping("/today")
    public ResponseEntity<AttendanceResponse> getToday(@AuthenticationPrincipal UUID userId) {
        return ResponseEntity.ok(attendanceService.getToday(userId));
    }

    @PostMapping("/today")
    public ResponseEntity<AttendanceResponse> recordAttendance(
            @AuthenticationPrincipal UUID userId,
            @Valid @RequestBody AttendanceOfficeRequest request
    ) {
        return ResponseEntity.ok(attendanceService.recordAttendance(userId, request));
    }
}
