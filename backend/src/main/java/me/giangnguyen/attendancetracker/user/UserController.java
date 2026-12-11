package me.giangnguyen.attendancetracker.user;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.user.dto.GetMeResponse;
import me.giangnguyen.attendancetracker.user.dto.UpdateProfileRequest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {
    private final UserService service;

    @GetMapping("/me")
    public ResponseEntity<GetMeResponse> getMe(@AuthenticationPrincipal UUID userId) {
        return ResponseEntity.ok(service.getMe(userId));
    }

    @PatchMapping(value = "/me", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<GetMeResponse> updateProfile(
            @AuthenticationPrincipal UUID userId,
            @Valid @ModelAttribute UpdateProfileRequest request
    ) {
        return ResponseEntity.ok(service.updateProfile(userId, request));
    }
}
