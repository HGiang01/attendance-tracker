package me.giangnguyen.attendancetracker.auth;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.auth.dto.ForgotPasswordRequest;
import me.giangnguyen.attendancetracker.auth.dto.LoginRequest;
import me.giangnguyen.attendancetracker.auth.dto.ResetPasswordRequest;
import jakarta.servlet.http.HttpServletRequest;
import me.giangnguyen.attendancetracker.auth.dto.LoginResponse;
import me.giangnguyen.attendancetracker.auth.dto.SignupOptionsResponse;
import me.giangnguyen.attendancetracker.auth.dto.SignupRequest;
import me.giangnguyen.attendancetracker.auth.token.TokenService;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;
    private final TokenService tokenService;

    @GetMapping("/signup-options")
    public ResponseEntity<SignupOptionsResponse> getSignupOptions() {
        return ResponseEntity.ok(authService.getSignupOptions());
    }

    @PostMapping("/signup")
    public ResponseEntity<Void> signup(@Valid @RequestBody SignupRequest request) {
        authService.signup(request);
        return ResponseEntity.status(201).build();
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(
            @Valid @RequestBody LoginRequest request,
            @CookieValue(name = "refresh_token", required = false) String currentToken) {
        LoginResponse response = authService.login(request, currentToken);
        var result = ResponseEntity.ok().cacheControl(CacheControl.noStore());
        if (response.refreshToken() == null) {
            return result.body(response);
        }

        return result.header(HttpHeaders.SET_COOKIE, tokenService.createRefreshCookie(response.refreshToken()))
                .body(response);
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<Void> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request, HttpServletRequest httpRequest) {
        authService.sendPasswordResetCode(request.email(), httpRequest.getRemoteAddr());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, tokenService.clearRefreshCookie()).build();
    }

    @PostMapping("/refresh")
    public ResponseEntity<LoginResponse> refresh(
            @CookieValue(name = "refresh_token", required = false) String token) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(authService.refresh(token));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = "refresh_token", required = false) String token) {
        authService.logout(token);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, tokenService.clearRefreshCookie()).build();
    }
}
