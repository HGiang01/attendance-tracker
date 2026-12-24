package me.giangnguyen.attendancetracker.request.approval;

import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.request.RequestAttachmentService;
import me.giangnguyen.attendancetracker.request.dto.PendingApprovalResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ApprovalInboxService {
    private final RequestApprovalRepository requestApprovalRepository;
    private final RequestAttachmentService requestAttachmentService;

    @PreAuthorize("hasRole('MANAGER')")
    @Transactional(readOnly = true)
    public List<PendingApprovalResponse> pending(UUID approver) {
        return requestApprovalRepository.findPendingApprovalsByApprover(approver).stream()
                .map(item -> new PendingApprovalResponse(item.id(), item.type(), item.requester(), item.category(),
                        item.startAt(), item.endAt(), item.reason(), requestAttachmentService.getAttachmentUrls(item.evidenceUrls())))
                .toList();
    }

    @PreAuthorize("hasRole('MANAGER')")
    @Transactional
    public void decide(UUID approver, UUID approval, boolean approve) {
        String status = approve ? "APPROVED" : "REJECTED";
        var decision = requestApprovalRepository.findPendingApprovalForDecision(approval, approver)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        var now = OffsetDateTime.now();
        decision.setStatus(status);
        decision.setDecidedAt(now);
        decision.getRequest().setStatus(status);
        decision.getRequest().setClosedAt(now);
        requestApprovalRepository.flush();
    }
}
