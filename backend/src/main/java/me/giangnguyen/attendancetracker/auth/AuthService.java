package me.giangnguyen.attendancetracker.auth;

import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.auth.dto.LoginRequest;
import me.giangnguyen.attendancetracker.auth.token.TokenService;
import me.giangnguyen.attendancetracker.auth.dto.LoginResponse;
import me.giangnguyen.attendancetracker.auth.dto.SignupRequest;
import me.giangnguyen.attendancetracker.auth.exception.InvalidCredentialsException;
import me.giangnguyen.attendancetracker.auth.exception.InvalidSignupException;
import me.giangnguyen.attendancetracker.consent.ConsentService;
import me.giangnguyen.attendancetracker.consent.type.ConsentPurpose;
import me.giangnguyen.attendancetracker.project.ProjectService;
import me.giangnguyen.attendancetracker.user.User;
import me.giangnguyen.attendancetracker.user.UserService;
import me.giangnguyen.attendancetracker.auth.dto.SignupOptionsResponse;
import me.giangnguyen.attendancetracker.user.exception.InactiveUserException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserService userService;
    private final ProjectService projectService;
    private final TokenService tokenService;
    private final ConsentService consentService;

    public SignupOptionsResponse getSignupOptions() {
        var options = userService.getSignupOptions();
        return new SignupOptionsResponse(options.managers(), options.positions(), projectService.getProjectOptions());
    }

    @Transactional
    public void signup(SignupRequest request) {
        if (exceedsBcryptLimit(request.password())) {
            throw new InvalidSignupException();
        }

        String passwordHash = tokenService.hashPassword(request.password());
        User user = userService.createInactiveUser(request, passwordHash);
        consentService.saveConsent(user, ConsentPurpose.ACCOUNT, request.consentVersion());
    }

    @Transactional
    public LoginResponse login(LoginRequest request, String currentToken) {
        String account = request.account().strip().toLowerCase(Locale.ROOT);
        User user = userService.findByAccount(account)
                .orElseThrow(InvalidCredentialsException::new);

        verifyCredentials(user, request.password());

        String accessToken = tokenService.generateToken(user.getId(), user.getRole());
        String refreshToken = tokenService.issueRefreshTokenIfNeeded(user.getId(), currentToken);

        return new LoginResponse(accessToken, refreshToken);
    }

    public LoginResponse refresh(String token) {
        return new LoginResponse(tokenService.refreshAccessToken(token), null);
    }

    public void logout(String token) {
        tokenService.revokeRefreshToken(token);
    }

    // Report inactive status only after the password has been verified.
    private void verifyCredentials(User user, String password) {
        if (exceedsBcryptLimit(password)) {
            throw new InvalidCredentialsException();
        }

        boolean matches = tokenService.matchesPassword(password, user.getPasswordHash());
        if (!matches) {
            throw new InvalidCredentialsException();
        }

        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new InactiveUserException();
        }
    }

    private boolean exceedsBcryptLimit(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length > 72;
    }
}
