package me.giangnguyen.attendancetracker.user;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import me.giangnguyen.attendancetracker.auth.exception.AuthenticationFailedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.project.Project;
import me.giangnguyen.attendancetracker.project.Shift;
import me.giangnguyen.attendancetracker.project.ShiftRepository;
import me.giangnguyen.attendancetracker.auth.dto.SignupRequest;
import me.giangnguyen.attendancetracker.auth.exception.DuplicateAccountException;
import me.giangnguyen.attendancetracker.auth.exception.InvalidSignupException;
import me.giangnguyen.attendancetracker.user.dto.GetMeResponse;
import me.giangnguyen.attendancetracker.user.dto.SignupOptions;
import me.giangnguyen.attendancetracker.user.dto.UpdateProfileRequest;
import me.giangnguyen.attendancetracker.user.exception.InactiveUserException;
import me.giangnguyen.attendancetracker.user.exception.UserNotFoundException;

@Service
@RequiredArgsConstructor
public class UserService {
    private final UserRepository userRepository;
    private final ShiftRepository shiftRepository;
    private final PositionRepository positionRepository;

    @Transactional(readOnly = true)
    public Optional<User> findByAccount(String account) {
        return userRepository.findByAccount(account);
    }

    @Transactional(readOnly = true)
    public SignupOptions getSignupOptions() {
        return new SignupOptions(userRepository.findSignupManagers(), positionRepository.findSignupPositions());
    }

    @Transactional
    public void createInactiveUser(SignupRequest request, String passwordHash) {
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
        boolean isManager = position.getLevel() >= 1;
        boolean isFieldWorker = request.defaultWorkMode() == SignupRequest.WorkMode.FIELD;
        if (isFieldWorker && position.getLevel() != 0) {
            throw new InvalidSignupException();
        }

        if (manager != null && (position.getLevel() == 2
                || manager.getPosition().getLevel() != position.getLevel() + 1)) {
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
        if (isManager) {
            user.setRole("MANAGER");
        } else {
            user.setRole(isFieldWorker ? "FIELD_WORKER" : "EMPLOYEE");
        }
        user.setIsAttendanceRequired(!isManager);
        user.setIsActive(false);

        userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public GetMeResponse getMe(UUID userId) {
        return toProfileResponse(getActiveUser(userId));
    }

    @Transactional(readOnly = true)
    public User getActiveUser(UUID userId) {
        requireUserId(userId);
        User user = userRepository.findById(userId).orElseThrow(UserNotFoundException::new);
        requireActiveUser(user);
        return user;
    }

    @Transactional
    public GetMeResponse updateProfile(UUID userId, UpdateProfileRequest request) {
        requireUserId(userId);
        User user = userRepository.findForUpdateById(userId).orElseThrow(UserNotFoundException::new);
        requireActiveUser(user);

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
                manager == null ? null : manager.getId(),
                project.getId(),
                shift.getId(),
                user.getDefaultWorkMode(),
                user.getRole(),
                user.getIsAttendanceRequired(),
                user.getCreatedAt(),
                user.getUpdatedAt());
    }

    private void requireActiveUser(User user) {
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
