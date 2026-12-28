package me.giangnguyen.attendancetracker.request;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.request.dto.ApprovalResultResponse;
import me.giangnguyen.attendancetracker.request.dto.CreateRequest;
import me.giangnguyen.attendancetracker.request.dto.PendingApprovalResponse;
import me.giangnguyen.attendancetracker.request.dto.RequestLimitQuery;
import me.giangnguyen.attendancetracker.request.dto.RequestLimitResponse;
import me.giangnguyen.attendancetracker.request.dto.RequestPreviewRequest;
import me.giangnguyen.attendancetracker.request.dto.RequestPreviewResponse;
import me.giangnguyen.attendancetracker.request.dto.SentRequestResponse;
import me.giangnguyen.attendancetracker.request.limit.RequestLimitService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/requests")
@RequiredArgsConstructor
public class RequestController {
    private final RequestService requestService;
    private final RequestLimitService requestLimitService;

    @GetMapping
    public ResponseEntity<List<SentRequestResponse>> getSentRequests(@AuthenticationPrincipal UUID userId) {
        return ResponseEntity.ok(requestService.getSentRequests(userId));
    }

    @GetMapping("/approvals")
    public ResponseEntity<List<PendingApprovalResponse>> getPendingApprovals(@AuthenticationPrincipal UUID userId) {
        return ResponseEntity.ok(requestService.getPendingApprovals(userId));
    }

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

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<UUID> create(
            @AuthenticationPrincipal UUID userId,
            @Valid @RequestPart("request") CreateRequest request,
            @RequestPart(value = "file", required = false) MultipartFile file) {
        return ResponseEntity.status(201).body(requestService.create(userId, request, file));
    }

    @PatchMapping("/{id}/approve")
    public ResponseEntity<ApprovalResultResponse> approve(@AuthenticationPrincipal UUID userId, @PathVariable UUID id) {
        return ResponseEntity.ok(new ApprovalResultResponse(requestService.decide(userId, id, true)));
    }

    @PatchMapping("/{id}/reject")
    public ResponseEntity<Void> reject(@AuthenticationPrincipal UUID userId, @PathVariable UUID id) {
        requestService.decide(userId, id, false);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal UUID userId, @PathVariable UUID id) {
        requestService.delete(userId, id);
        return ResponseEntity.noContent().build();
    }
}
