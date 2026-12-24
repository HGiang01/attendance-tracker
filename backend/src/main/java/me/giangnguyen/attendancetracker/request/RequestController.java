package me.giangnguyen.attendancetracker.request;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.request.dto.CreateRequest;
import me.giangnguyen.attendancetracker.request.dto.RequestLimitQuery;
import me.giangnguyen.attendancetracker.request.dto.RequestLimitResponse;
import me.giangnguyen.attendancetracker.request.dto.RequestPreviewRequest;
import me.giangnguyen.attendancetracker.request.dto.RequestPreviewResponse;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/requests")
@RequiredArgsConstructor
public class RequestController {
    private final RequestService requestService;
    private final RequestLimitService requestLimitService;

    @GetMapping("/limit")
    public ResponseEntity<RequestLimitResponse> getLimit(
            @AuthenticationPrincipal UUID userId,
            @Valid @ModelAttribute RequestLimitQuery query) {
        return ResponseEntity.ok(requestLimitService.getLimit(userId, query));
    }

    @PostMapping("/preview")
    public ResponseEntity<RequestPreviewResponse> preview(
            @AuthenticationPrincipal UUID userId,
            @Valid @RequestBody RequestPreviewRequest request) {
        return ResponseEntity.ok(requestService.preview(userId, request));
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<UUID> create(
            @AuthenticationPrincipal UUID userId,
            @Valid @RequestBody CreateRequest request) {
        return ResponseEntity.status(201).body(requestService.create(userId, request, null));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<UUID> createWithAttachment(
            @AuthenticationPrincipal UUID userId,
            @Valid @RequestPart("request") CreateRequest request,
            @RequestPart(value = "file", required = false) MultipartFile file) {
        return ResponseEntity.status(201).body(requestService.create(userId, request, file));
    }
}
