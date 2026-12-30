package me.giangnguyen.attendancetracker.admin;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.admin.dto.AdminUserResponse;
import me.giangnguyen.attendancetracker.admin.dto.MonthDataCountResponse;
import me.giangnguyen.attendancetracker.admin.dto.MonthlyStorageUsageResponse;
import me.giangnguyen.attendancetracker.admin.dto.UndeletedFilesResponse;
import me.giangnguyen.attendancetracker.admin.dto.UpdateUserAssignmentRequest;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceSettingsResponse;
import me.giangnguyen.attendancetracker.attendance.dto.UpdateAttendanceSettingsRequest;
import me.giangnguyen.attendancetracker.audit.dto.AuditLogResponse;
import me.giangnguyen.attendancetracker.audit.type.AuditAction;
import me.giangnguyen.attendancetracker.common.dto.PageResponse;
import me.giangnguyen.attendancetracker.user.dto.CreatePositionRequest;
import me.giangnguyen.attendancetracker.user.dto.PositionResponse;
import me.giangnguyen.attendancetracker.user.dto.UpdatePositionRequest;
import me.giangnguyen.attendancetracker.user.type.UserStatus;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class AdminController {
    private final AdminService adminService;

    @GetMapping("/users")
    public ResponseEntity<PageResponse<AdminUserResponse>> getUsers(
            @RequestParam(defaultValue = "") String search,
            @RequestParam(required = false) UUID projectId,
            @RequestParam(required = false) UUID positionId,
            @RequestParam(required = false) UserStatus status,
            @RequestParam(defaultValue = "0") int page
    ) {
        return ResponseEntity.ok(adminService.getUsers(search, projectId, positionId, status, page));
    }

    @PutMapping("/users/{userId}/assignment")
    public ResponseEntity<Void> updateUserAssignment(
            @AuthenticationPrincipal UUID adminId,
            @PathVariable UUID userId,
            @Valid @RequestBody UpdateUserAssignmentRequest request
    ) {
        adminService.updateUserAssignment(adminId, userId, request);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/users/{userId}/lock")
    public ResponseEntity<Void> lockUser(@AuthenticationPrincipal UUID adminId, @PathVariable UUID userId) {
        adminService.lockUser(adminId, userId);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/users/{userId}/unlock")
    public ResponseEntity<Void> unlockUser(@AuthenticationPrincipal UUID adminId, @PathVariable UUID userId) {
        adminService.unlockUser(adminId, userId);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/users/{userId}/activate")
    public ResponseEntity<Void> approveSignup(@AuthenticationPrincipal UUID adminId, @PathVariable UUID userId) {
        adminService.approveSignup(adminId, userId);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/users/{userId}/reject")
    public ResponseEntity<Void> rejectSignup(@AuthenticationPrincipal UUID adminId, @PathVariable UUID userId) {
        adminService.rejectSignup(adminId, userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/positions")
    public ResponseEntity<List<PositionResponse>> getPositions() {
        return ResponseEntity.ok(adminService.getPositions());
    }

    @PostMapping("/positions")
    public ResponseEntity<Void> createPosition(
            @AuthenticationPrincipal UUID adminId,
            @Valid @RequestBody CreatePositionRequest request
    ) {
        adminService.createPosition(adminId, request);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @PutMapping("/positions/{positionId}")
    public ResponseEntity<Void> updatePosition(
            @AuthenticationPrincipal UUID adminId,
            @PathVariable UUID positionId,
            @Valid @RequestBody UpdatePositionRequest request
    ) {
        adminService.updatePosition(adminId, positionId, request);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/positions/{positionId}")
    public ResponseEntity<Void> deletePosition(@AuthenticationPrincipal UUID adminId, @PathVariable UUID positionId) {
        adminService.deletePosition(adminId, positionId);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/attendance-settings")
    public ResponseEntity<AttendanceSettingsResponse> updateAttendanceSettings(
            @AuthenticationPrincipal UUID adminId,
            @Valid @RequestBody UpdateAttendanceSettingsRequest request
    ) {
        return ResponseEntity.ok(adminService.updateAttendanceSettings(adminId, request));
    }

    @GetMapping("/month-data/storage")
    public ResponseEntity<MonthlyStorageUsageResponse> getMonthlyStorageUsage() {
        return ResponseEntity.ok(adminService.getMonthlyStorageUsage());
    }

    @GetMapping("/month-data/months/{month}")
    public ResponseEntity<MonthDataCountResponse> countMonthData(@PathVariable YearMonth month) {
        return ResponseEntity.ok(adminService.countMonthData(month));
    }

    @DeleteMapping("/month-data/months/{month}")
    public ResponseEntity<MonthDataCountResponse> deleteMonthData(
            @AuthenticationPrincipal UUID adminId,
            @PathVariable YearMonth month,
            @RequestParam String confirmation
    ) {
        return ResponseEntity.ok(adminService.deleteMonthData(adminId, month, confirmation));
    }

    @GetMapping("/month-data/files")
    public ResponseEntity<UndeletedFilesResponse> getUndeletedFiles() {
        return ResponseEntity.ok(adminService.getUndeletedFiles());
    }

    @PostMapping("/month-data/files/retry")
    public ResponseEntity<Void> retryFileDeletion() {
        adminService.startFileDeletion();
        return ResponseEntity.accepted().build();
    }

    @GetMapping("/audit-logs")
    public ResponseEntity<PageResponse<AuditLogResponse>> getAuditLogs(
            @RequestParam(defaultValue = "") String search,
            @RequestParam(required = false) AuditAction action,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page
    ) {
        return ResponseEntity.ok(adminService.getAuditLogs(search, action, from, to, page));
    }
}
