package me.giangnguyen.attendancetracker.auth;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.auth.dto.LoginRequest;
import me.giangnguyen.attendancetracker.auth.token.TokenService;
import me.giangnguyen.attendancetracker.auth.dto.LoginResponse;
import me.giangnguyen.attendancetracker.auth.dto.SignupRequest;
import me.giangnguyen.attendancetracker.auth.dto.SignupOptionsResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService service;

    @GetMapping("/signup-options")
    public ResponseEntity<SignupOptionsResponse> getSignupOptions() {
        return ResponseEntity.ok(service.getSignupOptions());
    }

    @PostMapping("/signup")
    public ResponseEntity<Void> signup(@Valid @RequestBody SignupRequest request) {
        service.signup(request);
        return ResponseEntity.status(201).build();
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(
            @Valid @RequestBody LoginRequest request,
            @CookieValue(name = "refresh_token", required = false) String currentToken) {
        LoginResponse response = service.login(request, currentToken);
        var result = ResponseEntity.ok().cacheControl(CacheControl.noStore());
        if (response.refreshToken() == null) {
            return result.body(response);
        }

        ResponseCookie cookie = ResponseCookie.from("refresh_token", response.refreshToken())
                .httpOnly(true)
                .secure(true)
                .sameSite("Strict")
                .path("/api/v1/auth")
                .maxAge(TokenService.REFRESH_TOKEN_LIFETIME)
                .build();

        return result.header(HttpHeaders.SET_COOKIE, cookie.toString()).body(response);
    }
}
