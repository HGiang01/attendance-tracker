package me.giangnguyen.attendancetracker.user;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.user.dto.GetMeResponse;
import me.giangnguyen.attendancetracker.user.dto.PendingUserResponse;
import me.giangnguyen.attendancetracker.user.dto.UpdateProfileRequest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {
    private final UserService service;

    @GetMapping("/pending")
    public ResponseEntity<List<PendingUserResponse>> getPendingUsers(@AuthenticationPrincipal UUID managerId) {
        return ResponseEntity.ok(service.getPendingUsers(managerId));
    }

    @PatchMapping("/{userId}/activate")
    public ResponseEntity<Void> activateUser(@AuthenticationPrincipal UUID managerId, @PathVariable UUID userId) {
        service.activateUser(managerId, userId);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{userId}/reject")
    public ResponseEntity<Void> rejectUser(@AuthenticationPrincipal UUID managerId, @PathVariable UUID userId) {
        service.rejectUser(managerId, userId);
        return ResponseEntity.noContent().build();
    }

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
