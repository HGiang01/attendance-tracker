package me.giangnguyen.attendancetracker.request.approval;

import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.request.dto.PendingApprovalResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/approvals")
@RequiredArgsConstructor
public class ApprovalInboxController {
    private final ApprovalInboxService approvalInboxService;

    @GetMapping
    public ResponseEntity<List<PendingApprovalResponse>> pending(@AuthenticationPrincipal UUID userId) {
        return ResponseEntity.ok(approvalInboxService.pending(userId));
    }

    @PatchMapping("/{id}/approve")
    public ResponseEntity<Void> approve(@AuthenticationPrincipal UUID userId, @PathVariable UUID id) {
        approvalInboxService.decide(userId, id, true);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/reject")
    public ResponseEntity<Void> reject(@AuthenticationPrincipal UUID userId, @PathVariable UUID id) {
        approvalInboxService.decide(userId, id, false);
        return ResponseEntity.noContent().build();
    }
}
