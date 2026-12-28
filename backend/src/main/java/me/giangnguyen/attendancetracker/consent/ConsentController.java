package me.giangnguyen.attendancetracker.consent;

import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.consent.dto.ConsentRequest;
import me.giangnguyen.attendancetracker.consent.dto.ConsentResponse;

@RestController
@RequestMapping("/api/v1/consents")
@RequiredArgsConstructor
public class ConsentController {
    private final ConsentService consentService;

    @GetMapping("/me")
    public ResponseEntity<List<ConsentResponse>> getUserConsents(@AuthenticationPrincipal UUID userId) {
        return ResponseEntity.ok(consentService.getUserConsents(userId));
    }

    @PostMapping("/me")
    public ResponseEntity<List<ConsentResponse>> grantConsent(
            @AuthenticationPrincipal UUID userId,
            @Valid @RequestBody ConsentRequest request
    ) {
        return ResponseEntity.ok(consentService.grantConsent(userId, request));
    }

    @PatchMapping("/me/location-photo/withdraw")
    public ResponseEntity<List<ConsentResponse>> withdrawLocationPhotoConsent(@AuthenticationPrincipal UUID userId) {
        return ResponseEntity.ok(consentService.withdrawLocationPhotoConsent(userId));
    }
}
