package me.giangnguyen.attendancetracker.request;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.request.dto.RequestDraft;
import me.giangnguyen.attendancetracker.request.dto.RequestPreviewResponse;
import me.giangnguyen.attendancetracker.request.dto.SubmitRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/requests")
@RequiredArgsConstructor
public class RequestController {
    private final RequestSubmissionService requestSubmissionService;

    @PostMapping("/preview")
    public ResponseEntity<RequestPreviewResponse> preview(
            @AuthenticationPrincipal UUID userId,
            @Valid @RequestBody RequestDraft draft) {
        return ResponseEntity.ok(requestSubmissionService.preview(userId, draft));
    }

    @PostMapping
    public ResponseEntity<UUID> submit(@AuthenticationPrincipal UUID userId, @Valid @RequestBody SubmitRequest request) {
        return ResponseEntity.status(201).body(requestSubmissionService.submit(userId, request));
    }
}
