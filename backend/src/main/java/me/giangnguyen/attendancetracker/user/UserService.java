package me.giangnguyen.attendancetracker.user;

import java.util.Locale;
import java.util.UUID;

import me.giangnguyen.attendancetracker.auth.exception.AuthenticationFailedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.project.Project;
import me.giangnguyen.attendancetracker.project.ProjectShift;
import me.giangnguyen.attendancetracker.project.Shift;
import me.giangnguyen.attendancetracker.project.ProjectRepository;
import me.giangnguyen.attendancetracker.auth.dto.SignupRequest;
import me.giangnguyen.attendancetracker.auth.exception.DuplicateAccountException;
import me.giangnguyen.attendancetracker.auth.exception.InvalidSignupException;
import me.giangnguyen.attendancetracker.user.dto.GetMeResponse;
import me.giangnguyen.attendancetracker.user.dto.UpdateProfileRequest;
import me.giangnguyen.attendancetracker.user.exception.InactiveUserException;
import me.giangnguyen.attendancetracker.user.exception.UserNotFoundException;

@Service
@RequiredArgsConstructor
public class UserService {
    private final UserRepository userRepository;
    private final ProjectRepository projectRepository;
    private final PositionRepository positionRepository;

    @Transactional
    public void createInactiveUser(SignupRequest request, String passwordHash) {
        String email = request.email().strip().toLowerCase(Locale.ROOT);
        if (userRepository.existsActiveAccount(email, request.citizenId(), request.phoneNumber())) {
            throw new DuplicateAccountException();
        }

        User manager = null;
        if (request.managerId() != null) {
            manager = userRepository.findById(request.managerId())
                    .orElseThrow(InvalidSignupException::new);
        }

        Project project = projectRepository.findById(request.defaultProjectId())
                .orElseThrow(InvalidSignupException::new);
        Position position = positionRepository.findById(request.positionId())
                .orElseThrow(InvalidSignupException::new);

        Shift shift = project.getProjectShifts().stream()
                .map(ProjectShift::getShift)
                .filter(candidate -> request.defaultShiftId().equals(candidate.getId()))
                .findFirst().orElseThrow(InvalidSignupException::new);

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
        user.setRole("FIELD".equals(project.getWorkMode()) ? "FIELD_WORKER" : "EMPLOYEE");
        user.setIsAttendanceRequired(true);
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
