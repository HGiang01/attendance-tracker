package me.giangnguyen.attendancetracker.form;

import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.form.dto.CreateFormRequest;
import me.giangnguyen.attendancetracker.form.dto.FormListItemResponse;
import me.giangnguyen.attendancetracker.form.dto.FormResponse;
import me.giangnguyen.attendancetracker.form.dto.UpdateFormRequest;
import me.giangnguyen.attendancetracker.user.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FormService {
    private final FormRepository formRepository;
    private final UserService userService;

    @PreAuthorize("isAuthenticated()")
    public List<FormListItemResponse> list(String search) {
        return formRepository.findFormsWithWorkflowStatus(null, search.strip(), false).stream()
                .map(form -> new FormListItemResponse(
                        form.id(), form.code(), form.name(), form.subName(), form.configured()))
                .toList();
    }

    @PreAuthorize("isAuthenticated()")
    public FormResponse get(UUID userId, UUID id) {
        return getFormResponse(id, "MANAGER".equals(userService.getActiveUser(userId).getRole()));
    }

    @PreAuthorize("hasRole('MANAGER')")
    @Transactional
    public FormResponse create(UUID userId, CreateFormRequest request) {
        requireLevelTwo(userId);
        Form form = new Form();
        form.setCode(request.code());
        setNames(form, request.name(), request.subName());
        formRepository.saveAndFlush(form);
        return getFormResponse(form.getId(), true);
    }

    @PreAuthorize("hasRole('MANAGER')")
    @Transactional
    public FormResponse update(UUID userId, UUID id, UpdateFormRequest request) {
        requireLevelTwo(userId);
        Form form = lockForUpdate(id);
        if (!form.getCode().equals(request.code()) && formRepository.isInUse(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }

        form.setCode(request.code());
        setNames(form, request.name(), request.subName());
        formRepository.saveAndFlush(form);
        return getFormResponse(id, true);
    }

    @PreAuthorize("hasRole('MANAGER')")
    @Transactional
    public void delete(UUID userId, UUID id) {
        requireLevelTwo(userId);
        formRepository.delete(lockForUpdate(id));
        formRepository.flush();
    }

    public Form findForm(UUID id) {
        return formRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @Transactional
    public Form lockForUpdate(UUID id) {
        return formRepository.findForUpdate(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    public Form forSubmission(UUID id, boolean lock) {
        return (lock ? formRepository.findForSubmission(id) : formRepository.findById(id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST));
    }

    private FormResponse getFormResponse(UUID id, boolean showWorkflow) {
        return formRepository.findFormsWithWorkflowStatus(id, "", showWorkflow).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private void setNames(Form form, String name, String subName) {
        form.setName(name.strip());
        form.setSubName(subName == null || subName.isBlank() ? form.getName() : subName.strip());
    }

    private boolean canManage(UUID userId) {
        var user = userService.getActiveUser(userId);
        return "MANAGER".equals(user.getRole()) && user.getPosition() != null && user.getPosition().getLevel() == 2;
    }

    private void requireLevelTwo(UUID userId) {
        if (!canManage(userId)) {
            throw new AccessDeniedException("Only level 2 managers can manage forms");
        }
    }
}
