package me.giangnguyen.attendancetracker.workflow;

import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.audit.AuditService;
import me.giangnguyen.attendancetracker.audit.type.AuditAction;
import me.giangnguyen.attendancetracker.form.Form;
import me.giangnguyen.attendancetracker.form.FormService;
import me.giangnguyen.attendancetracker.user.User;
import me.giangnguyen.attendancetracker.user.UserService;
import me.giangnguyen.attendancetracker.workflow.approval.ApprovalWorkflow;
import me.giangnguyen.attendancetracker.workflow.approval.ApprovalWorkflowRepository;
import me.giangnguyen.attendancetracker.workflow.dto.UpdateWorkflowRequest;
import me.giangnguyen.attendancetracker.workflow.dto.WorkflowResponse;
import me.giangnguyen.attendancetracker.workflow.dto.WorkflowRule;
import me.giangnguyen.attendancetracker.workflow.exception.InvalidWorkflowException;
import me.giangnguyen.attendancetracker.workflow.exception.NoMatchingWorkflowRuleException;
import me.giangnguyen.attendancetracker.workflow.exception.WorkflowConflictException;
import me.giangnguyen.attendancetracker.workflow.step.ApprovalStep;
import me.giangnguyen.attendancetracker.workflow.step.ApprovalStepRepository;
import me.giangnguyen.attendancetracker.workflow.type.WorkflowMatch;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class WorkflowService {
    private final ApprovalWorkflowRepository approvalWorkflowRepository;
    private final ApprovalStepRepository approvalStepRepository;
    private final FormService formService;
    private final UserService userService;
    private final AuditService auditService;

    @PreAuthorize("hasRole('MANAGER')")
    @Transactional(readOnly = true)
    public WorkflowResponse get(UUID userId, UUID formId) {
        requireLevelTwo(userId);
        return getWorkflowResponse(formService.findForm(formId));
    }

    @PreAuthorize("hasRole('MANAGER')")
    @Transactional
    // The form list shows which forms have no workflow.
    @CacheEvict(cacheNames = "forms", allEntries = true)
    public WorkflowResponse save(UUID userId, UUID formId, UpdateWorkflowRequest update) {
        User manager = requireLevelTwo(userId);
        Form form = formService.lockForUpdate(formId);
        var current = approvalWorkflowRepository.findByFormIdAndIsActiveTrue(formId);
        if (!Objects.equals(current.map(ApprovalWorkflow::getId).orElse(null), update.workflowId())) {
            throw new WorkflowConflictException();
        }
        if (update.rules().isEmpty()) {
            throw new InvalidWorkflowException();
        }

        Map<String, String> previousValues = current.isPresent() ? auditValues(getWorkflowResponse(form)) : Map.of();
        current.ifPresent(previous -> {
            previous.setIsActive(false);
            approvalWorkflowRepository.flush();
        });
        var workflow = new ApprovalWorkflow();
        workflow.setForm(form);
        workflow.setName(update.name().strip());
        workflow.setCreatedById(userId);
        workflow.setIsActive(true);
        approvalWorkflowRepository.save(workflow);

        int order = 0;
        for (WorkflowRule rule : update.rules()) {
            order++;
            if ("LEVEL".equals(rule.stepType())) {
                if (order != update.rules().size() || rule.threshold() != null || rule.compareOperator() != null) {
                    throw new InvalidWorkflowException();
                }
            } else if (rule.threshold() == null || rule.compareOperator() == null
                    || ("COUNT".equals(rule.stepType()) && rule.threshold().stripTrailingZeros().scale() > 0)) {
                throw new InvalidWorkflowException();
            }
            var step = new ApprovalStep();
            step.setApprovalWorkflow(workflow);
            step.setStepOrder((short) order);
            step.setStepType(rule.stepType());
            step.setCompareOperator(rule.compareOperator());
            step.setThreshold(rule.threshold());
            step.setApprovalLevel((short) rule.approvalLevel());
            approvalStepRepository.save(step);
        }

        WorkflowResponse saved = getWorkflowResponse(form);
        if (!auditValues(saved).equals(previousValues)) {
            auditService.recordChange(manager, AuditAction.WORKFLOW_UPDATED, formId, form.getName(),
                    previousValues, auditValues(saved));
        }
        return saved;
    }

    @Transactional(readOnly = true)
    public WorkflowMatch firstMatch(UUID formId, long count, BigDecimal hours) {
        return approvalWorkflowRepository.findByFormIdAndIsActiveTrue(formId).stream()
                .flatMap(workflow -> approvalStepRepository.findByApprovalWorkflowIdOrderByStepOrder(workflow.getId()).stream())
                .filter(step -> matches(step, count, hours))
                .findFirst()
                .map(step -> new WorkflowMatch(step.getId(), step.getApprovalLevel(), hours))
                .orElseThrow(NoMatchingWorkflowRuleException::new);
    }

    private WorkflowResponse getWorkflowResponse(Form form) {
        return approvalWorkflowRepository.findByFormIdAndIsActiveTrue(form.getId())
                .map(workflow -> new WorkflowResponse(workflow.getId(), workflow.getName(),
                        approvalStepRepository.findByApprovalWorkflowIdOrderByStepOrder(workflow.getId()).stream()
                                .map(step -> new WorkflowRule(step.getStepType(), step.getCompareOperator(),
                                        step.getThreshold(), step.getApprovalLevel()))
                                .toList()))
                .orElseGet(() -> new WorkflowResponse(null, defaultWorkflowName(form), List.of()));
    }

    /** Writes rules as "DURATION > 24 → 2; LEVEL → 1", where the last number is the approval level. */
    private Map<String, String> auditValues(WorkflowResponse workflow) {
        String rules = workflow.rules().stream()
                .map(rule -> "LEVEL".equals(rule.stepType())
                        ? "LEVEL → " + rule.approvalLevel()
                        : "%s %s %s → %d".formatted(rule.stepType(), rule.compareOperator(),
                                rule.threshold().stripTrailingZeros().toPlainString(), rule.approvalLevel()))
                .collect(Collectors.joining("; "));
        return Map.of("name", workflow.name(), "rules", rules);
    }

    private String defaultWorkflowName(Form form) {
        String name = "Quy trình " + form.getName();
        if (name.length() <= 255) {
            return name;
        }
        int end = Character.isHighSurrogate(name.charAt(254)) ? 254 : 255;
        return name.substring(0, end).stripTrailing();
    }

    private boolean matches(ApprovalStep step, long count, BigDecimal hours) {
        if ("LEVEL".equals(step.getStepType())) {
            return true;
        }
        BigDecimal amount = "COUNT".equals(step.getStepType()) ? BigDecimal.valueOf(count) : hours;
        int comparison = amount.compareTo(step.getThreshold());
        return switch (step.getCompareOperator()) {
            case "<" -> comparison < 0;
            case "<=" -> comparison <= 0;
            case "=" -> comparison == 0;
            case ">=" -> comparison >= 0;
            case ">" -> comparison > 0;
            default -> false;
        };
    }

    private User requireLevelTwo(UUID userId) {
        User user = userService.getActiveUser(userId);
        if (user.getPosition() == null || user.getPosition().getLevel() != 2) {
            throw new AccessDeniedException("Only level 2 can configure approvals");
        }
        return user;
    }
}
