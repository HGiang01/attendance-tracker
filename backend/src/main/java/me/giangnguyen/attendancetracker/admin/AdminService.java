package me.giangnguyen.attendancetracker.admin;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Stream;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.admin.dto.AdminUserResponse;
import me.giangnguyen.attendancetracker.admin.dto.AdminUserResponse.Reference;
import me.giangnguyen.attendancetracker.admin.dto.MonthDataCountResponse;
import me.giangnguyen.attendancetracker.admin.dto.MonthlyStorageUsageResponse;
import me.giangnguyen.attendancetracker.admin.dto.MonthlyStorageUsageResponse.Usage;
import me.giangnguyen.attendancetracker.admin.dto.UndeletedFilesResponse;
import me.giangnguyen.attendancetracker.admin.dto.UpdateUserAssignmentRequest;
import me.giangnguyen.attendancetracker.admin.exception.InvalidMonthDeletionException;
import me.giangnguyen.attendancetracker.admin.exception.InvalidUserAssignmentException;
import me.giangnguyen.attendancetracker.admin.exception.UserChangeNotAllowedException;
import me.giangnguyen.attendancetracker.attendance.AttendanceService;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceSettingsResponse;
import me.giangnguyen.attendancetracker.attendance.dto.UpdateAttendanceSettingsRequest;
import me.giangnguyen.attendancetracker.audit.AuditService;
import me.giangnguyen.attendancetracker.audit.dto.AuditLogResponse;
import me.giangnguyen.attendancetracker.audit.type.AuditAction;
import me.giangnguyen.attendancetracker.auth.token.TokenService;
import me.giangnguyen.attendancetracker.common.dto.PageResponse;
import me.giangnguyen.attendancetracker.common.util.ImageStorageUtil;
import me.giangnguyen.attendancetracker.project.shift.Shift;
import me.giangnguyen.attendancetracker.project.shift.ShiftService;
import me.giangnguyen.attendancetracker.request.RequestService;
import me.giangnguyen.attendancetracker.user.Position;
import me.giangnguyen.attendancetracker.user.User;
import me.giangnguyen.attendancetracker.user.UserService;
import me.giangnguyen.attendancetracker.user.dto.CreatePositionRequest;
import me.giangnguyen.attendancetracker.user.dto.PositionResponse;
import me.giangnguyen.attendancetracker.user.dto.UpdatePositionRequest;
import me.giangnguyen.attendancetracker.user.exception.InactiveUserException;
import me.giangnguyen.attendancetracker.user.type.UserStatus;
import software.amazon.awssdk.core.exception.SdkException;

@Service
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminService {
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter MONTH_CONFIRMATION_FORMAT = DateTimeFormatter.ofPattern("MM/yyyy");
    private static final int USERS_PER_PAGE = 20;

    private final UserService userService;
    private final ShiftService shiftService;
    private final RequestService requestService;
    private final AttendanceService attendanceService;
    private final TokenService tokenService;
    private final AuditService auditService;
    private final ImageStorageUtil imageStorageUtil;
    private final StoredFileDeletionRepository storedFileDeletionRepository;

    @Transactional(readOnly = true)
    public PageResponse<AdminUserResponse> getUsers(String search, UUID projectId, UUID positionId,
                                                    UserStatus status, int page) {
        Page<User> users = userService.getUsers(search, projectId, positionId, status,
                PageRequest.of(page, USERS_PER_PAGE));
        Map<UUID, Long> pendingApprovalsByUser = requestService.countPendingApprovals(
                users.stream().map(User::getId).toList());

        return PageResponse.of(users,
                user -> toAdminUserResponse(user, pendingApprovalsByUser.getOrDefault(user.getId(), 0L)));
    }

    @Transactional
    @CacheEvict(cacheNames = "signupOptions", allEntries = true)
    public void updateUserAssignment(UUID adminId, UUID userId, UpdateUserAssignmentRequest request) {
        User admin = userService.getActiveUser(adminId);
        User user = userService.getUserForUpdate(userId);
        if ("ADMIN".equals(user.getRole())) {
            throw new UserChangeNotAllowedException("ADMIN_NOT_EDITABLE",
                    "An administrator's assignment cannot be changed");
        }

        Position newPosition = userService.findPosition(request.positionId())
                .orElseThrow(InvalidUserAssignmentException::new);
        short newLevel = newPosition.getLevel();
        boolean isFieldWorker = "FIELD".equals(request.workMode());
        if (isFieldWorker && newLevel != 0) {
            throw new InvalidUserAssignmentException();
        }

        if (newLevel != user.getPosition().getLevel()) {
            if (userService.hasSubordinates(userId)) {
                throw new UserChangeNotAllowedException("USER_HAS_SUBORDINATES", "The user still manages other accounts");
            }
            requireNoPendingApprovals(userId);
        }

        User newManager = null;
        if (request.managerId() != null) {
            newManager = userService.findActiveManager(request.managerId())
                    .filter(manager -> manager.getPosition().getLevel() == newLevel + 1)
                    .orElseThrow(InvalidUserAssignmentException::new);
        }
        Shift newShift = shiftService.getRequestShift(request.projectId(), request.shiftId());

        Map<String, String> oldAssignment = assignmentAuditValues(user);
        user.setPosition(newPosition);
        user.setManager(newManager);
        user.setDefaultProject(newShift.getProject());
        user.setDefaultShift(newShift);
        user.setDefaultWorkMode(request.workMode());
        if (newLevel >= 1) {
            user.setRole("MANAGER");
        } else {
            user.setRole(isFieldWorker ? "FIELD_WORKER" : "EMPLOYEE");
        }
        user.setIsAttendanceRequired(newLevel != 2);

        Map<String, String> newAssignment = assignmentAuditValues(user);
        if (!newAssignment.equals(oldAssignment)) {
            auditService.recordChange(admin, AuditAction.USER_ASSIGNMENT_UPDATED, userId, user.getFullName(),
                    oldAssignment, newAssignment);
        }
    }

    @Transactional
    @CacheEvict(cacheNames = "signupOptions", allEntries = true)
    public void lockUser(UUID adminId, UUID userId) {
        // Admins locking each other at the same time wait here, and the second one is then no longer active.
        // The acting admin always stays active, so the last admin can never be locked.
        User admin = userService.getActiveAdminsForUpdate().stream()
                .filter(activeAdmin -> activeAdmin.getId().equals(adminId))
                .findFirst()
                .orElseThrow(InactiveUserException::new);
        if (userId.equals(adminId)) {
            throw new UserChangeNotAllowedException("CANNOT_LOCK_SELF", "You cannot lock your own account");
        }

        User user = userService.getUserForUpdate(userId);
        requireStatus(user, UserStatus.ACTIVE);
        // A new request takes a shared lock on its approver, so none can be added after this check.
        requireNoPendingApprovals(userId);

        user.setIsActive(false);
        user.setLockedAt(OffsetDateTime.now());
        tokenService.revokeUserRefreshTokens(userId);
        auditService.recordChange(admin, AuditAction.USER_LOCKED, userId, user.getFullName(),
                Map.of("status", "ACTIVE"), Map.of("status", "LOCKED"));
    }

    @Transactional
    @CacheEvict(cacheNames = "signupOptions", allEntries = true)
    public void unlockUser(UUID adminId, UUID userId) {
        User admin = userService.getActiveUser(adminId);
        User user = userService.getUserForUpdate(userId);
        requireStatus(user, UserStatus.LOCKED);

        user.setIsActive(true);
        user.setLockedAt(null);
        auditService.recordChange(admin, AuditAction.USER_UNLOCKED, userId, user.getFullName(),
                Map.of("status", "LOCKED"), Map.of("status", "ACTIVE"));
    }

    /** Only signups without a manager, such as level 2. The others are reviewed by the manager they chose. */
    @Transactional
    @CacheEvict(cacheNames = "signupOptions", allEntries = true)
    public void approveSignup(UUID adminId, UUID userId) {
        User admin = userService.getActiveUser(adminId);
        userService.activatePendingUser(admin, userService.getPendingUserWithoutManagerForUpdate(userId));
    }

    @Transactional
    public void rejectSignup(UUID adminId, UUID userId) {
        User admin = userService.getActiveUser(adminId);
        userService.rejectPendingUser(admin, userService.getPendingUserWithoutManagerForUpdate(userId));
    }

    @Transactional(readOnly = true)
    public List<PositionResponse> getPositions() {
        return userService.getPositions();
    }

    @Transactional
    @CacheEvict(cacheNames = "signupOptions", allEntries = true)
    public void createPosition(UUID adminId, CreatePositionRequest request) {
        userService.createPosition(userService.getActiveUser(adminId), request);
    }

    @Transactional
    @CacheEvict(cacheNames = "signupOptions", allEntries = true)
    public void updatePosition(UUID adminId, UUID positionId, UpdatePositionRequest request) {
        userService.updatePosition(userService.getActiveUser(adminId), positionId, request);
    }

    @Transactional
    @CacheEvict(cacheNames = "signupOptions", allEntries = true)
    public void deletePosition(UUID adminId, UUID positionId) {
        userService.deletePosition(userService.getActiveUser(adminId), positionId);
    }

    @Transactional
    @CacheEvict(cacheNames = "attendanceSettings", allEntries = true)
    public AttendanceSettingsResponse updateAttendanceSettings(UUID adminId, UpdateAttendanceSettingsRequest request) {
        return attendanceService.updateSettings(userService.getActiveUser(adminId), request);
    }

    // shortcut: lists the whole bucket on every call, cache the result if it grows past some 100,000 files.
    public MonthlyStorageUsageResponse getMonthlyStorageUsage() {
        Map<String, YearMonth> monthsByPhotoKey = attendanceService.getMonthsByPhotoKey();
        Map<String, YearMonth> monthsByAttachmentKey = requestService.getMonthsByAttachmentKey();
        Map<YearMonth, Usage> photoUsageByMonth = new TreeMap<>();
        Map<YearMonth, Usage> attachmentUsageByMonth = new TreeMap<>();
        Usage unknownUsage = Usage.EMPTY;

        for (var storedFile : imageStorageUtil.getStoredFileSizes().entrySet()) {
            String objectKey = storedFile.getKey();
            long bytes = storedFile.getValue();
            if (monthsByPhotoKey.containsKey(objectKey)) {
                photoUsageByMonth.merge(monthsByPhotoKey.get(objectKey), Usage.EMPTY.plus(bytes),
                        (usage, firstFile) -> usage.plus(bytes));
            } else if (monthsByAttachmentKey.containsKey(objectKey)) {
                attachmentUsageByMonth.merge(monthsByAttachmentKey.get(objectKey), Usage.EMPTY.plus(bytes),
                        (usage, firstFile) -> usage.plus(bytes));
            } else {
                unknownUsage = unknownUsage.plus(bytes);
            }
        }

        List<MonthlyStorageUsageResponse.Month> newestMonthsFirst = Stream
                .concat(photoUsageByMonth.keySet().stream(), attachmentUsageByMonth.keySet().stream())
                .distinct()
                .sorted((first, second) -> second.compareTo(first))
                .map(month -> new MonthlyStorageUsageResponse.Month(month,
                        photoUsageByMonth.getOrDefault(month, Usage.EMPTY),
                        attachmentUsageByMonth.getOrDefault(month, Usage.EMPTY)))
                .toList();
        return new MonthlyStorageUsageResponse(newestMonthsFirst, unknownUsage);
    }

    /** Counts what deleteMonthData would delete. */
    @Transactional(readOnly = true)
    public MonthDataCountResponse countMonthData(YearMonth month) {
        if (!month.isBefore(YearMonth.now(VIETNAM))) {
            throw new InvalidMonthDeletionException("MONTH_NOT_ENDED", "Only months that have ended can be deleted");
        }

        var attendanceCount = attendanceService.countAttendanceByMonth(month);
        var requestCount = requestService.countRequestsByMonth(month);
        return new MonthDataCountResponse(
                attendanceCount.workDays(), attendanceCount.schedules(), attendanceCount.events(),
                requestCount.requests(), requestCount.pendingRequests(), requestCount.approvals(),
                attendanceCount.files() + requestCount.files());
    }

    /** Deletes every user's attendance and requests of an ended month. Files are deleted only after the commit. */
    @Transactional
    public MonthDataCountResponse deleteMonthData(UUID adminId, YearMonth month, String typedMonth) {
        MonthDataCountResponse deletedCount = countMonthData(month);
        String expectedMonth = MONTH_CONFIRMATION_FORMAT.format(month);
        if (!expectedMonth.equals(typedMonth.strip())) {
            throw new InvalidMonthDeletionException("MONTH_CONFIRMATION_MISMATCH", "Type the month again to confirm");
        }

        User admin = userService.getActiveUser(adminId);
        // Requests come first because their lock stops an approval from adding work days meanwhile.
        List<String> attachmentKeys = requestService.deleteRequestsByMonth(month);
        List<String> photoKeys = attendanceService.deleteAttendanceByMonth(month);

        // Saved with the deletion, so no file is forgotten if the application stops before deleting it.
        storedFileDeletionRepository.saveAll(Stream.concat(attachmentKeys.stream(), photoKeys.stream())
                // Skip legacy values that are not object keys.
                .filter(objectKey -> objectKey.startsWith("requests/") || objectKey.startsWith("attendance/"))
                .distinct()
                .map(this::toStoredFileDeletion)
                .toList());
        auditService.recordChange(admin, AuditAction.MONTH_DATA_DELETED, null, expectedMonth,
                monthDataAuditValues(deletedCount), Map.of());

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                startFileDeletion();
            }
        });
        return deletedCount;
    }

    @Transactional(readOnly = true)
    public UndeletedFilesResponse getUndeletedFiles() {
        return new UndeletedFilesResponse(storedFileDeletionRepository.count(),
                storedFileDeletionRepository.findTop50ByErrorIsNotNullOrderByObjectKey().stream()
                        .map(file -> new UndeletedFilesResponse.FailedFile(file.getObjectKey(), file.getError()))
                        .toList());
    }

    /**
     * Deletes every waiting file in the background, because a month can hold thousands. A retry also picks up files
     * left behind when the application stopped. Deleting a missing file changes nothing.
     */
    public void startFileDeletion() {
        Thread.startVirtualThread(this::deleteWaitingFiles);
    }

    void deleteWaitingFiles() {
        for (StoredFileDeletion file : storedFileDeletionRepository.findAll()) {
            try {
                imageStorageUtil.deleteImage(file.getObjectKey());
                storedFileDeletionRepository.deleteFinished(file.getId());
            } catch (SdkException ex) {
                // Keep the key for a retry and continue with the other files.
                storedFileDeletionRepository.saveError(file.getId(), String.valueOf(ex.getMessage()));
            }
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> getAuditLogs(String search, AuditAction action, LocalDate from, LocalDate to,
                                                       int page) {
        return auditService.getAuditLogs(search, action, from, to, page);
    }

    private void requireStatus(User user, UserStatus requiredStatus) {
        if (statusOf(user) != requiredStatus) {
            throw new UserChangeNotAllowedException("USER_STATUS_CHANGED", "The account is no longer " + requiredStatus);
        }
    }

    private void requireNoPendingApprovals(UUID userId) {
        if (!requestService.countPendingApprovals(List.of(userId)).isEmpty()) {
            throw new UserChangeNotAllowedException("USER_HAS_PENDING_APPROVALS",
                    "The user still has requests to decide");
        }
    }

    private UserStatus statusOf(User user) {
        if (Boolean.TRUE.equals(user.getIsActive())) {
            return UserStatus.ACTIVE;
        }
        return user.getLockedAt() == null ? UserStatus.PENDING : UserStatus.LOCKED;
    }

    private AdminUserResponse toAdminUserResponse(User user, long pendingApprovals) {
        Position position = user.getPosition();
        User manager = user.getManager();
        return new AdminUserResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhoneNumber(),
                user.getRole(),
                statusOf(user),
                new Reference(position.getId(), position.getName()),
                position.getLevel(),
                manager == null ? null : new Reference(manager.getId(), manager.getFullName()),
                new Reference(user.getDefaultProject().getId(), user.getDefaultProject().getName()),
                new Reference(user.getDefaultShift().getId(), user.getDefaultShift().getName()),
                user.getDefaultWorkMode(),
                pendingApprovals,
                user.getCreatedAt());
    }

    private StoredFileDeletion toStoredFileDeletion(String objectKey) {
        StoredFileDeletion file = new StoredFileDeletion();
        file.setObjectKey(objectKey);
        return file;
    }

    private Map<String, String> assignmentAuditValues(User user) {
        // HashMap accepts the missing manager of level 2.
        Map<String, String> values = new HashMap<>();
        values.put("position", user.getPosition().getName());
        values.put("manager", user.getManager() == null ? null : user.getManager().getFullName());
        values.put("project", user.getDefaultProject().getName());
        values.put("shift", user.getDefaultShift().getName());
        values.put("workMode", user.getDefaultWorkMode());
        values.put("role", user.getRole());
        return values;
    }

    private Map<String, String> monthDataAuditValues(MonthDataCountResponse count) {
        return Map.of(
                "workDays", String.valueOf(count.workDays()),
                "schedules", String.valueOf(count.schedules()),
                "events", String.valueOf(count.events()),
                "requests", String.valueOf(count.requests()),
                "pendingRequests", String.valueOf(count.pendingRequests()),
                "approvals", String.valueOf(count.approvals()),
                "files", String.valueOf(count.files()));
    }
}
