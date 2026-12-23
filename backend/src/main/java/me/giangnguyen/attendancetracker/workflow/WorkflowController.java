package me.giangnguyen.attendancetracker.workflow;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.workflow.dto.UpdateWorkflowRequest;
import me.giangnguyen.attendancetracker.workflow.dto.WorkflowResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/workflows")
@RequiredArgsConstructor
public class WorkflowController {
    private final WorkflowService workflowService;

    @GetMapping("/{formId}")
    public ResponseEntity<WorkflowResponse> get(@AuthenticationPrincipal UUID userId, @PathVariable UUID formId) {
        return ResponseEntity.ok(workflowService.get(userId, formId));
    }

    @PutMapping("/{formId}")
    public ResponseEntity<WorkflowResponse> save(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID formId,
            @Valid @RequestBody UpdateWorkflowRequest update) {
        return ResponseEntity.ok(workflowService.save(userId, formId, update));
    }
}
