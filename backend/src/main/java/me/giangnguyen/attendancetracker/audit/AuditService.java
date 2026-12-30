package me.giangnguyen.attendancetracker.audit;

import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.audit.dto.AuditLogResponse;
import me.giangnguyen.attendancetracker.audit.type.AuditAction;
import me.giangnguyen.attendancetracker.common.dto.PageResponse;
import me.giangnguyen.attendancetracker.user.User;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AuditService {
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final int PAGE_SIZE = 20;

    private final AuditLogRepository auditLogRepository;

    /**
     * Joins the caller's transaction, so an entry exists only if the change was saved. Keeps only values that differ.
     * Never pass passwords, tokens, citizen IDs or coordinates.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordChange(User changedBy, AuditAction action, UUID targetId, String targetName,
                             Map<String, String> oldValues, Map<String, String> newValues) {
        AuditLog auditLog = new AuditLog();
        auditLog.setActorId(changedBy.getId());
        auditLog.setActorName(changedBy.getFullName());
        auditLog.setAction(action);
        auditLog.setTargetId(targetId);
        auditLog.setTargetName(targetName);
        auditLog.setOldValues(withoutEqualValues(oldValues, newValues));
        auditLog.setNewValues(withoutEqualValues(newValues, oldValues));
        auditLog.setCreatedAt(OffsetDateTime.now());
        auditLogRepository.save(auditLog);
    }

    private Map<String, String> withoutEqualValues(Map<String, String> values, Map<String, String> others) {
        return values.entrySet().stream()
                .filter(entry -> entry.getValue() != null
                        && !Objects.equals(entry.getValue(), others.get(entry.getKey())))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> getAuditLogs(String search, AuditAction action, LocalDate from, LocalDate to,
                                                       int page) {
        // Treat SQL pattern characters in user input as literal text.
        String keyword = search.strip().replace("!", "!!").replace("%", "!%").replace("_", "!_");
        LocalDate firstDate = from == null ? LocalDate.EPOCH : from;
        LocalDate lastDate = to == null ? LocalDate.now(VIETNAM) : to;

        return PageResponse.of(auditLogRepository.findAuditLogs(keyword, action,
                        firstDate.atStartOfDay(VIETNAM).toOffsetDateTime(),
                        lastDate.plusDays(1).atStartOfDay(VIETNAM).toOffsetDateTime(),
                        PageRequest.of(page, PAGE_SIZE)),
                auditLog -> new AuditLogResponse(auditLog.getId(), auditLog.getCreatedAt(), auditLog.getActorName(),
                        auditLog.getAction(), auditLog.getTargetName(), auditLog.getOldValues(),
                        auditLog.getNewValues()));
    }
}
