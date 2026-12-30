package me.giangnguyen.attendancetracker.form;

import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.audit.AuditService;
import me.giangnguyen.attendancetracker.audit.type.AuditAction;
import me.giangnguyen.attendancetracker.form.dto.FormPolicyRequest;
import me.giangnguyen.attendancetracker.form.dto.CreateFormRequest;
import me.giangnguyen.attendancetracker.form.dto.FormPolicyResponse;
import me.giangnguyen.attendancetracker.form.dto.FormListItemResponse;
import me.giangnguyen.attendancetracker.form.dto.FormResponse;
import me.giangnguyen.attendancetracker.form.dto.UpdateFormRequest;
import me.giangnguyen.attendancetracker.form.exception.FormAlreadyExistsException;
import me.giangnguyen.attendancetracker.form.exception.FormInUseException;
import me.giangnguyen.attendancetracker.form.exception.FormNotFoundException;
import me.giangnguyen.attendancetracker.form.exception.InvalidFormException;
import me.giangnguyen.attendancetracker.form.exception.InvalidFormLimitException;
import me.giangnguyen.attendancetracker.form.policy.FormPolicy;
import me.giangnguyen.attendancetracker.form.policy.FormPolicyRepository;
import me.giangnguyen.attendancetracker.form.type.FormType;
import me.giangnguyen.attendancetracker.form.type.LimitPeriod;
import me.giangnguyen.attendancetracker.form.type.LimitUnit;
import me.giangnguyen.attendancetracker.user.User;
import me.giangnguyen.attendancetracker.user.UserService;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FormService {
    private final FormRepository formRepository;
    private final FormPolicyRepository formPolicyRepository;
    private final UserService userService;
    private final AuditService auditService;

    @PreAuthorize("isAuthenticated()")
    // Searches are too varied to be worth caching.
    @Cacheable(cacheNames = "forms", key = "'all'", condition = "#search.isBlank()")
    public List<FormListItemResponse> list(String search) {
        return formRepository.findFormsWithWorkflowStatus(null, search.strip(), false).stream()
                .map(form -> new FormListItemResponse(
                        form.id(), form.type(), form.name(), form.configured()))
                .toList();
    }

    @PreAuthorize("isAuthenticated()")
    public FormResponse get(UUID userId, UUID id) {
        return getFormResponse(id, "MANAGER".equals(userService.getActiveUser(userId).getRole()));
    }

    @PreAuthorize("hasRole('MANAGER')")
    @Transactional
    @CacheEvict(cacheNames = "forms", allEntries = true)
    public FormResponse create(UUID userId, CreateFormRequest request) {
        User manager = requireLevelTwo(userId);
        validateLimit(request.type(), request.policy());
        String name = request.name().strip();
        if (formRepository.existsByTypeAndName(request.type(), name)) {
            throw new FormAlreadyExistsException();
        }

        Form form = new Form();
        form.setType(request.type());
        form.setName(name);
        formRepository.saveAndFlush(form);
        if (request.policy() != null) {
            savePolicy(form, request.policy(), new FormPolicy());
        }
        FormResponse created = getFormResponse(form.getId(), true);
        auditService.recordChange(manager, AuditAction.FORM_CREATED, form.getId(), name, Map.of(), auditValues(created));
        return created;
    }

    @PreAuthorize("hasRole('MANAGER')")
    @Transactional
    @CacheEvict(cacheNames = "forms", allEntries = true)
    public FormResponse update(UUID userId, UUID id, UpdateFormRequest request) {
        User manager = requireLevelTwo(userId);
        validateLimit(request.type(), request.policy());
        Form form = lockForUpdate(id);
        FormResponse previous = getFormResponse(id, true);
        if (form.getType() != request.type() && formRepository.isInUse(id)) {
            throw new FormInUseException();
        }

        String name = request.name().strip();
        if (formRepository.existsByTypeAndNameAndIdNot(request.type(), name, id)) {
            throw new FormAlreadyExistsException();
        }

        if (form.getType() != request.type() && request.policy() == null) {
            formPolicyRepository.findById(id).ifPresent(existing -> {
                if (existing.getLimitUnit() != null && !existing.getLimitUnit().supports(request.type())) {
                    throw new InvalidFormLimitException("UNSUPPORTED_FORM_UNIT", "The limit unit does not match the form type.");
                }
            });
        }
        form.setType(request.type());
        form.setName(name);
        formRepository.saveAndFlush(form);
        if (request.policy() != null) {
            var policy = formPolicyRepository.findById(id).orElseGet(FormPolicy::new);
            savePolicy(form, request.policy(), policy);
        }

        FormResponse updated = getFormResponse(id, true);
        if (!auditValues(updated).equals(auditValues(previous))) {
            auditService.recordChange(manager, AuditAction.FORM_UPDATED, id, name, auditValues(previous), auditValues(updated));
        }
        return updated;
    }

    @PreAuthorize("hasRole('MANAGER')")
    @Transactional
    @CacheEvict(cacheNames = "forms", allEntries = true)
    public void delete(UUID userId, UUID id) {
        User manager = requireLevelTwo(userId);
        Form form = lockForUpdate(id);
        if (formRepository.hasRequests(id)) {
            throw new FormInUseException();
        }

        auditService.recordChange(manager, AuditAction.FORM_DELETED, id, form.getName(),
                auditValues(getFormResponse(id, true)), Map.of());
        formPolicyRepository.deleteById(id);
        formRepository.delete(form);
        formRepository.flush();
    }

    public Form findForm(UUID id) {
        return formRepository.findById(id).orElseThrow(FormNotFoundException::new);
    }

    @Transactional
    public Form lockForUpdate(UUID id) {
        return formRepository.findForUpdate(id).orElseThrow(FormNotFoundException::new);
    }

    public Form forSubmission(UUID id, boolean lock) {
        return (lock ? formRepository.findForSubmission(id) : formRepository.findById(id))
                .orElseThrow(InvalidFormException::new);
    }

    private void validateLimit(FormType type, FormPolicyRequest policy) {
        if (policy == null) {
            return;
        }

        boolean hasValue = policy.limitValue() != null;
        boolean hasUnit = policy.limitUnit() != null;
        boolean fixedPeriod = policy.limitPeriod() != null && policy.limitPeriod() != LimitPeriod.BY_AGREEMENT;
        if (hasValue != hasUnit || hasValue != fixedPeriod) {
            throw new InvalidFormLimitException();
        }
        if (hasUnit && !policy.limitUnit().supports(type)) {
            throw new InvalidFormLimitException("UNSUPPORTED_FORM_UNIT", "The limit unit does not match the form type.");
        }
        if (policy.limitUnit() == LimitUnit.COUNT && (policy.limitValue().stripTrailingZeros().scale() > 0
                || policy.limitPeriod() == LimitPeriod.PER_EVENT)) {
            throw new InvalidFormLimitException("INVALID_FORM_COUNT", "Use a whole request count and a recurring period.");
        }
    }

    private void savePolicy(Form form, FormPolicyRequest request, FormPolicy policy) {
        String description = stripToNull(request.description());
        String legalBasis = stripToNull(request.legalBasis());
        if (description == null && legalBasis == null && request.limitValue() == null
                && request.limitUnit() == null && request.limitPeriod() == null) {
            if (policy.getFormId() != null) {
                formPolicyRepository.delete(policy);
            }
            return;
        }

        if (policy.getFormId() != null) {
            policy.setUpdatedAt(OffsetDateTime.now());
        }
        policy.setForm(form);
        policy.setDescription(description);
        policy.setLimitValue(request.limitValue());
        policy.setLimitUnit(request.limitUnit());
        policy.setLimitPeriod(request.limitPeriod());
        policy.setLegalBasis(legalBasis);
        formPolicyRepository.save(policy);
    }

    private String stripToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private FormResponse getFormResponse(UUID id, boolean showWorkflow) {
        var form = formRepository.findFormsWithWorkflowStatus(id, "", showWorkflow).stream().findFirst()
                .orElseThrow(FormNotFoundException::new);
        return new FormResponse(form.id(), form.type(), form.name(), form.configured(), form.workflowName(), getPolicy(id));
    }

    public FormPolicyResponse getPolicy(UUID id) {
        return formPolicyRepository.findById(id)
                .map(item -> new FormPolicyResponse(item.getDescription(), item.getLimitValue(),
                        item.getLimitUnit(), item.getLimitPeriod(), item.getLegalBasis()))
                .orElse(null);
    }

    private Map<String, String> auditValues(FormResponse form) {
        // HashMap accepts missing limits.
        Map<String, String> values = new HashMap<>();
        values.put("type", form.type());
        values.put("name", form.name());
        FormPolicyResponse policy = form.policy();
        if (policy != null) {
            values.put("description", policy.description());
            values.put("limitValue", policy.limitValue() == null
                    ? null : policy.limitValue().stripTrailingZeros().toPlainString());
            values.put("limitUnit", Objects.toString(policy.limitUnit(), null));
            values.put("limitPeriod", Objects.toString(policy.limitPeriod(), null));
            values.put("legalBasis", policy.legalBasis());
        }
        return values;
    }

    private User requireLevelTwo(UUID userId) {
        User user = userService.getActiveUser(userId);
        if (!"MANAGER".equals(user.getRole()) || user.getPosition() == null || user.getPosition().getLevel() != 2) {
            throw new AccessDeniedException("Only level 2 managers can manage forms");
        }
        return user;
    }
}
