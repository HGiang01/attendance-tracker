package me.giangnguyen.attendancetracker.user;

import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.user.dto.GetMeResponse;
import me.giangnguyen.attendancetracker.user.dto.UpdateProfileRequest;
import me.giangnguyen.attendancetracker.user.exception.InactiveUserException;
import me.giangnguyen.attendancetracker.user.exception.UserNotFoundException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserService {
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public GetMeResponse getMe(UUID userId) {
        requireUserId(userId);
        User user = userRepository.findById(userId).orElseThrow(UserNotFoundException::new);
        requireActiveUser(user);
        return toProfileResponse(user);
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
        Position position = user.getPositions();
        User manager = user.getUsers();
        return new GetMeResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getCitizenId(),
                user.getPhoneNumber(),
                position == null ? null : position.getId(),
                manager == null ? null : manager.getId(),
                user.getRole(),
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
            throw new BadCredentialsException("Authentication is required");
        }
    }
}
