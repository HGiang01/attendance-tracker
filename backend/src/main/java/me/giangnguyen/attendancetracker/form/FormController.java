package me.giangnguyen.attendancetracker.form;

import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.form.dto.CreateFormRequest;
import me.giangnguyen.attendancetracker.form.dto.FormResponse;
import me.giangnguyen.attendancetracker.form.dto.UpdateFormRequest;

@RestController
@RequestMapping("/api/v1/forms")
@RequiredArgsConstructor
public class FormController {
    private final FormService formService;

    @GetMapping
    public ResponseEntity<List<FormResponse>> list(@AuthenticationPrincipal UUID userId,
                                                   @RequestParam(defaultValue = "") String search) {
        return ResponseEntity.ok(formService.list(userId, search));
    }

    @GetMapping("/{id}")
    public ResponseEntity<FormResponse> get(@AuthenticationPrincipal UUID userId, @PathVariable UUID id) {
        return ResponseEntity.ok(formService.get(userId, id));
    }

    @PostMapping
    public ResponseEntity<FormResponse> create(@AuthenticationPrincipal UUID userId,
                                               @Valid @RequestBody CreateFormRequest request) {
        FormResponse created = formService.create(userId, request);
        var location = ServletUriComponentsBuilder.fromCurrentRequestUri().path("/{id}")
                .buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<FormResponse> update(@AuthenticationPrincipal UUID userId, @PathVariable UUID id,
                                               @Valid @RequestBody UpdateFormRequest request) {
        return ResponseEntity.ok(formService.update(userId, id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal UUID userId, @PathVariable UUID id) {
        formService.delete(userId, id);
        return ResponseEntity.noContent().build();
    }
}
