package me.giangnguyen.attendancetracker.auth;

import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.auth.dto.LoginRequest;
import me.giangnguyen.attendancetracker.auth.dto.LoginResponse;
import me.giangnguyen.attendancetracker.auth.dto.ResetPasswordRequest;
import me.giangnguyen.attendancetracker.auth.dto.SignupOptionsResponse;
import me.giangnguyen.attendancetracker.auth.dto.SignupRequest;
import me.giangnguyen.attendancetracker.auth.exception.InvalidCredentialsException;
import me.giangnguyen.attendancetracker.auth.exception.InvalidPasswordException;
import me.giangnguyen.attendancetracker.auth.exception.InvalidResetCodeException;
import me.giangnguyen.attendancetracker.auth.exception.InvalidSignupException;
import me.giangnguyen.attendancetracker.auth.exception.TooManyResetRequestsException;
import me.giangnguyen.attendancetracker.auth.token.TokenService;
import me.giangnguyen.attendancetracker.consent.ConsentService;
import me.giangnguyen.attendancetracker.consent.type.ConsentPurpose;
import me.giangnguyen.attendancetracker.project.ProjectService;
import me.giangnguyen.attendancetracker.user.User;
import me.giangnguyen.attendancetracker.user.UserService;
import me.giangnguyen.attendancetracker.user.exception.InactiveUserException;
import me.giangnguyen.attendancetracker.user.exception.LockedUserException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AuthService {
    private static final Duration CODE_LIFETIME = Duration.ofMinutes(5);
    private static final Duration RESEND_DELAY = Duration.ofMinutes(1);
    private static final Duration LIMIT_PERIOD = Duration.ofHours(1);
    private static final int MAX_CODES_PER_EMAIL = 5;
    // Colleagues in one office share an IP address.
    private static final int MAX_CODES_PER_IP = 30;
    private static final int MAX_ATTEMPTS = 5;

    // One script, so a counter can never be left without an expiry.
    private static final RedisScript<Long> INCREMENT = RedisScript.of("""
            local count = redis.call('INCR', KEYS[1])
            if count == 1 then redis.call('EXPIRE', KEYS[1], ARGV[1]) end
            return count
            """, Long.class);

    private final UserService userService;
    private final ProjectService projectService;
    private final TokenService tokenService;
    private final ConsentService consentService;
    private final StringRedisTemplate stringRedisTemplate;
    private final JavaMailSender javaMailSender;
    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${spring.mail.username}")
    private String sender;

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
        String account = normalize(request.account());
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

    /** Behaves the same for unknown emails, so callers cannot find out who has an account. */
    public void sendPasswordResetCode(String requestedEmail, String ipAddress) {
        String email = normalize(requestedEmail);
        String code = "%06d".formatted(secureRandom.nextInt(1_000_000));
        requireSendAllowed(email, ipAddress);
        stringRedisTemplate.opsForValue().set(codeKey(email), tokenService.hashPassword(code), CODE_LIFETIME);
        stringRedisTemplate.delete(attemptsKey(email));

        // Sending takes seconds, which would also reveal that the account exists.
        findActiveUser(email).ifPresent(user -> {
            String name = user.getFullName();
            Thread.startVirtualThread(() -> sendPasswordResetMail(name, email, code));
        });
    }

    /** Signs the user out everywhere once their current access token expires. */
    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        if (exceedsBcryptLimit(request.newPassword())) {
            throw new InvalidPasswordException();
        }

        String email = normalize(request.email());
        useCode(email, request.code());

        User user = findActiveUser(email).orElseThrow(InvalidResetCodeException::new);
        userService.updatePassword(user.getId(), tokenService.hashPassword(request.newPassword()));
        tokenService.revokeUserRefreshTokens(user.getId());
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

        if (user.getLockedAt() != null) {
            throw new LockedUserException();
        }
        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new InactiveUserException();
        }
    }

    private boolean exceedsBcryptLimit(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length > 72;
    }

    private void requireSendAllowed(String email, String ipAddress) {
        if (increment("password-reset:ip:" + ipAddress, LIMIT_PERIOD) > MAX_CODES_PER_IP) {
            throw new TooManyResetRequestsException();
        }

        boolean isFirstInDelay = Boolean.TRUE.equals(stringRedisTemplate.opsForValue()
                .setIfAbsent("password-reset:delay:" + email, "1", RESEND_DELAY));
        if (!isFirstInDelay || increment("password-reset:sent:" + email, LIMIT_PERIOD) > MAX_CODES_PER_EMAIL) {
            throw new TooManyResetRequestsException();
        }
    }

    private void useCode(String email, String code) {
        String codeHash = stringRedisTemplate.opsForValue().get(codeKey(email));
        // Count before comparing, so parallel guesses cannot exceed the limit.
        if (codeHash == null || increment(attemptsKey(email), CODE_LIFETIME) > MAX_ATTEMPTS
                || !tokenService.matchesPassword(code, codeHash)) {
            throw new InvalidResetCodeException();
        }

        // Only one of several parallel requests deletes the code and may use it.
        if (!Boolean.TRUE.equals(stringRedisTemplate.delete(codeKey(email)))) {
            throw new InvalidResetCodeException();
        }
    }

    private long increment(String key, Duration period) {
        return stringRedisTemplate.execute(INCREMENT, List.of(key), String.valueOf(period.toSeconds()));
    }

    private Optional<User> findActiveUser(String email) {
        return userService.findByAccount(email).filter(user -> Boolean.TRUE.equals(user.getIsActive()));
    }

    private void sendPasswordResetMail(String name, String email, String code) {
        javaMailSender.send(mimeMessage -> {
            String minutes = String.valueOf(CODE_LIFETIME.toMinutes());
            String html = new ClassPathResource("templates/password-reset.html")
                    .getContentAsString(StandardCharsets.UTF_8)
                    .replace("{{code}}", code)
                    .replace("{{minutes}}", minutes)
                    .replace("{{name}}", HtmlUtils.htmlEscape(name, "UTF-8"));
            // Shown by mail apps that do not display HTML.
            String text = "Mã xác nhận đổi mật khẩu của bạn là: %s\nMã có hiệu lực trong %s phút. Không gửi mã này cho bất kỳ ai."
                    .formatted(code, minutes);

            var message = new MimeMessageHelper(mimeMessage, true, "UTF-8");
            message.setFrom(sender, "DiG Trần Vương");
            message.setTo(email);
            message.setSubject("Mã xác nhận đổi mật khẩu");
            message.setText(text, html);
            message.addInline("logo", new ClassPathResource("templates/logo.png"));
        });
    }

    private String normalize(String account) {
        return account.strip().toLowerCase(Locale.ROOT);
    }

    private String codeKey(String email) {
        return "password-reset:code:" + email;
    }

    private String attemptsKey(String email) {
        return "password-reset:attempts:" + email;
    }
}
