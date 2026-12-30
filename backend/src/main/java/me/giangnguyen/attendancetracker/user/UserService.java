package me.giangnguyen.attendancetracker.user;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.audit.AuditService;
import me.giangnguyen.attendancetracker.audit.type.AuditAction;
import me.giangnguyen.attendancetracker.auth.dto.SignupRequest;
import me.giangnguyen.attendancetracker.auth.exception.AuthenticationFailedException;
import me.giangnguyen.attendancetracker.auth.exception.DuplicateAccountException;
import me.giangnguyen.attendancetracker.auth.exception.InvalidSignupException;
import me.giangnguyen.attendancetracker.project.Project;
import me.giangnguyen.attendancetracker.project.shift.Shift;
import me.giangnguyen.attendancetracker.project.shift.ShiftRepository;
import me.giangnguyen.attendancetracker.user.dto.CreatePositionRequest;
import me.giangnguyen.attendancetracker.user.dto.GetMeResponse;
import me.giangnguyen.attendancetracker.user.dto.PendingUserResponse;
import me.giangnguyen.attendancetracker.user.dto.PositionResponse;
import me.giangnguyen.attendancetracker.user.dto.SignupOptions;
import me.giangnguyen.attendancetracker.user.dto.UpdatePositionRequest;
import me.giangnguyen.attendancetracker.user.dto.UpdateProfileRequest;
import me.giangnguyen.attendancetracker.user.exception.InactiveUserException;
import me.giangnguyen.attendancetracker.user.exception.LockedUserException;
import me.giangnguyen.attendancetracker.user.exception.PositionAlreadyExistsException;
import me.giangnguyen.attendancetracker.user.exception.PositionInUseException;
import me.giangnguyen.attendancetracker.user.exception.PositionNotFoundException;
import me.giangnguyen.attendancetracker.user.exception.UserNotFoundException;
import me.giangnguyen.attendancetracker.user.type.UserStatus;

@Service
@RequiredArgsConstructor
public class UserService {
    private final UserRepository userRepository;
    private final ShiftRepository shiftRepository;
    private final PositionRepository positionRepository;
    private final AuditService auditService;

    @PreAuthorize("hasRole('MANAGER')")
    @Transactional(readOnly = true)
    public List<PendingUserResponse> getPendingUsers(UUID managerId) {
        return userRepository.findPendingUsers(managerId).stream()
                .map(this::toPendingUserResponse)
                .toList();
    }

    private PendingUserResponse toPendingUserResponse(User user) {
        Position position = user.getPosition();
        User manager = user.getManager();
        return new PendingUserResponse(
                user.getId(),
                user.getCreatedAt(),
                new PendingUserResponse.PersonalInfo(
                        user.getFullName(), user.getEmail(), user.getCitizenId(), user.getPhoneNumber()),
                new PendingUserResponse.PositionDetails(position.getId(), position.getName(), position.getLevel()),
                new PendingUserResponse.ManagerDetails(manager.getId(), manager.getFullName()),
                new PendingUserResponse.WorkDetails(
                        user.getRole(), user.getDefaultWorkMode(), user.getIsAttendanceRequired()),
                toProjectDetails(user.getDefaultProject()),
                toShiftDetails(user.getDefaultShift()));
    }

    private PendingUserResponse.ProjectDetails toProjectDetails(Project project) {
        return new PendingUserResponse.ProjectDetails(
                project.getId(),
                project.getName(),
                project.getLocation(),
                project.getStartDate(),
                project.getEndDate());
    }

    private PendingUserResponse.ShiftDetails toShiftDetails(Shift shift) {
        return new PendingUserResponse.ShiftDetails(
                shift.getId(),
                shift.getName(),
                shift.getStartTime(),
                shift.getEndTime(),
                shift.getBreakStartTime(),
                shift.getBreakEndTime(),
                shift.getWorkingDays());
    }

    @PreAuthorize("hasRole('MANAGER')")
    @Transactional
    @CacheEvict(cacheNames = "signupOptions", allEntries = true)
    public void activateUser(UUID managerId, UUID userId) {
        User user = getPendingUserForUpdate(managerId, userId);
        activatePendingUser(user.getManager(), user);
    }

    /** The caller must have checked that the reviewer may decide on this signup. */
    @Transactional
    public void activatePendingUser(User reviewer, User user) {
        if (userRepository.existsActiveAccount(user.getEmail(), user.getCitizenId(), user.getPhoneNumber())) {
            throw new DuplicateAccountException();
        }

        user.setIsActive(true);
        auditService.recordChange(reviewer, AuditAction.USER_APPROVED, user.getId(), user.getFullName(),
                Map.of("status", "PENDING"), Map.of("status", "ACTIVE"));
        deletePendingUsers(user.getEmail(), user.getCitizenId());
    }

    @PreAuthorize("hasRole('MANAGER')")
    @Transactional
    public void rejectUser(UUID managerId, UUID userId) {
        User user = getPendingUserForUpdate(managerId, userId);
        rejectPendingUser(user.getManager(), user);
    }

    /** The caller must have checked that the reviewer may decide on this signup. */
    @Transactional
    public void rejectPendingUser(User reviewer, User user) {
        auditService.recordChange(reviewer, AuditAction.USER_REJECTED, user.getId(), user.getFullName(),
                Map.of("status", "PENDING"), Map.of("status", "REJECTED"));
        deletePendingUsers(user.getEmail(), user.getCitizenId());
    }

    private User getPendingUserForUpdate(UUID managerId, UUID userId) {
        return userRepository.findPendingUserForUpdate(userId, managerId)
                .orElseThrow(UserNotFoundException::new);
    }

    private void deletePendingUsers(String email, String citizenId) {
        userRepository.deleteAllByAccount(email, citizenId);
    }

    @Transactional(readOnly = true)
    public Page<User> getUsers(String search, UUID projectId, UUID positionId, UserStatus status, Pageable pageable) {
        // Treat SQL pattern characters in user input as literal text.
        String keyword = search.strip().replace("!", "!!").replace("%", "!%").replace("_", "!_");
        return userRepository.findUsers(keyword, projectId, positionId, status == null ? "ALL" : status.name(), pageable);
    }

    @Transactional
    public User getUserForUpdate(UUID userId) {
        return userRepository.findForUpdateById(userId).orElseThrow(UserNotFoundException::new);
    }

    @Transactional
    public User getPendingUserWithoutManagerForUpdate(UUID userId) {
        return userRepository.findPendingUserWithoutManagerForUpdate(userId).orElseThrow(UserNotFoundException::new);
    }

    @Transactional
    public List<User> getActiveAdminsForUpdate() {
        return userRepository.findActiveAdminsForUpdate();
    }

    @Transactional(readOnly = true)
    public boolean hasSubordinates(UUID userId) {
        return userRepository.existsByManagerId(userId);
    }

    @Transactional(readOnly = true)
    public Optional<User> findActiveManager(UUID managerId) {
        return userRepository.findSignupManagerById(managerId);
    }

    @Transactional(readOnly = true)
    public Optional<Position> findPosition(UUID positionId) {
        return positionRepository.findById(positionId);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public List<PositionResponse> getPositions() {
        return positionRepository.findPositionsWithUserCount();
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public void createPosition(User admin, CreatePositionRequest request) {
        String name = request.name().strip();
        if (positionRepository.existsByNameIgnoreCase(name)) {
            throw new PositionAlreadyExistsException();
        }

        Position position = new Position();
        position.setName(name);
        position.setLevel(request.level());
        positionRepository.save(position);
        auditService.recordChange(admin, AuditAction.POSITION_CREATED, position.getId(), name,
                Map.of(), positionAuditValues(position));
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public void updatePosition(User admin, UUID positionId, UpdatePositionRequest request) {
        Position position = positionRepository.findById(positionId).orElseThrow(PositionNotFoundException::new);
        String name = request.name().strip();
        if (positionRepository.existsByNameIgnoreCaseAndIdNot(name, positionId)) {
            throw new PositionAlreadyExistsException();
        }

        Map<String, String> oldValues = positionAuditValues(position);
        position.setName(name);
        Map<String, String> newValues = positionAuditValues(position);
        if (!newValues.equals(oldValues)) {
            auditService.recordChange(admin, AuditAction.POSITION_UPDATED, positionId, name, oldValues, newValues);
        }
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public void deletePosition(User admin, UUID positionId) {
        Position position = positionRepository.findById(positionId).orElseThrow(PositionNotFoundException::new);
        if (userRepository.existsByPositionId(positionId)) {
            throw new PositionInUseException();
        }

        positionRepository.delete(position);
        auditService.recordChange(admin, AuditAction.POSITION_DELETED, positionId, position.getName(),
                positionAuditValues(position), Map.of());
    }

    private Map<String, String> positionAuditValues(Position position) {
        return Map.of("name", position.getName(), "level", position.getLevel().toString());
    }

    @Transactional(readOnly = true)
    public Optional<User> findByAccount(String account) {
        return userRepository.findByAccount(account);
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "signupOptions", unless = "#result.positions().isEmpty()")
    public SignupOptions getSignupOptions() {
        return new SignupOptions(userRepository.findSignupManagers(), positionRepository.findSignupPositions());
    }

    @Transactional
    public User createInactiveUser(SignupRequest request, String passwordHash) {
        String email = request.email().strip().toLowerCase(Locale.ROOT);
        if (userRepository.existsActiveAccount(email, request.citizenId(), request.phoneNumber())) {
            throw new DuplicateAccountException();
        }

        User manager = null;
        if (request.managerId() != null) {
            manager = userRepository.findSignupManagerById(request.managerId())
                    .orElseThrow(InvalidSignupException::new);
        }

        Shift shift = shiftRepository.findByIdAndProjectId(request.defaultShiftId(), request.defaultProjectId())
                .orElseThrow(InvalidSignupException::new);
        Project project = shift.getProject();

        Position position = positionRepository.findById(request.positionId())
                .orElseThrow(InvalidSignupException::new);
        short level = position.getLevel();
        boolean isFieldWorker = request.defaultWorkMode() == SignupRequest.WorkMode.FIELD;
        if (isFieldWorker && level != 0) {
            throw new InvalidSignupException();
        }

        if (manager != null && (level == 2 || manager.getPosition().getLevel() != level + 1)) {
            throw new InvalidSignupException();
        }

        User user = new User();
        user.setFullName(request.fullName().strip());
        user.setEmail(email);
        user.setCitizenId(request.citizenId());
        user.setPhoneNumber(request.phoneNumber());
        user.setPasswordHash(passwordHash);
        user.setManager(manager);
        user.setPosition(position);
        user.setDefaultProject(project);
        user.setDefaultShift(shift);
        user.setDefaultWorkMode(request.defaultWorkMode().name());
        if (level >= 1) {
            user.setRole("MANAGER");
        } else {
            user.setRole(isFieldWorker ? "FIELD_WORKER" : "EMPLOYEE");
        }
        user.setIsAttendanceRequired(level != 2);
        user.setIsActive(false);

        return userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public GetMeResponse getMe(UUID userId) {
        return toProfileResponse(getActiveUser(userId));
    }

    @Transactional(readOnly = true)
    public List<User> getApprovers(UUID requester, int level) {
        return userRepository.findByIsActiveTrueAndRoleAndPositionLevelAndIdNotOrderByFullNameAscIdAsc(
                "MANAGER", (short) level, requester);
    }

    @Transactional(readOnly = true)
    public List<User> getUsersWithRequiredAttendanceSince(OffsetDateTime since) {
        return userRepository.findUsersWithRequiredAttendanceSince(since);
    }

    @Transactional(readOnly = true)
    public Optional<User> findApproverForSubmission(UUID id, int level) {
        return userRepository.findApproverForSubmission(id, (short) level);
    }

    @Transactional(readOnly = true)
    public User getActiveUser(UUID userId) {
        requireUserId(userId);
        User user = userRepository.findById(userId).orElseThrow(UserNotFoundException::new);
        requireActiveUser(user);
        return user;
    }

    @Transactional
    public User lockActiveUser(UUID userId) {
        requireUserId(userId);
        User user = userRepository.findForUpdateById(userId).orElseThrow(UserNotFoundException::new);
        requireActiveUser(user);
        return user;
    }

    @Transactional
    @CacheEvict(cacheNames = "signupOptions", allEntries = true)
    public GetMeResponse updateProfile(UUID userId, UpdateProfileRequest request) {
        User user = lockActiveUser(userId);

        if (request.fullName() != null) {
            user.setFullName(request.fullName().strip());
        }
        if (request.email() != null) {
            user.setEmail(request.email());
        }
        if (request.citizenId() != null) {
            user.setCitizenId(request.citizenId());
        }
        if (request.phoneNumber() != null) {
            user.setPhoneNumber(request.phoneNumber().isBlank() ? null : request.phoneNumber().strip());
        }

        return toProfileResponse(user);
    }

    @Transactional
    public void updatePassword(UUID userId, String passwordHash) {
        userRepository.updatePasswordHash(userId, passwordHash);
    }

    private GetMeResponse toProfileResponse(User user) {
        Position position = user.getPosition();
        User manager = user.getManager();
        Project project = user.getDefaultProject();
        Shift shift = user.getDefaultShift();

        return new GetMeResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getCitizenId(),
                user.getPhoneNumber(),
                position == null ? null : position.getId(),
                position == null ? null : position.getName(),
                position == null ? null : position.getLevel(),
                manager == null ? null : manager.getId(),
                manager == null ? null : manager.getFullName(),
                project.getId(),
                project.getName(),
                shift.getId(),
                shift.getName(),
                shift.getStartTime(),
                shift.getEndTime(),
                user.getDefaultWorkMode(),
                user.getRole(),
                user.getIsAttendanceRequired(),
                user.getCreatedAt(),
                user.getUpdatedAt());
    }

    private void requireActiveUser(User user) {
        if (user.getLockedAt() != null) {
            throw new LockedUserException();
        }
        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new InactiveUserException();
        }
    }

    private void requireUserId(UUID userId) {
        if (userId == null) {
            throw new AuthenticationFailedException();
        }
    }
}
