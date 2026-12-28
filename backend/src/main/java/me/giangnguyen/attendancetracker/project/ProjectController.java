package me.giangnguyen.attendancetracker.project;

import lombok.RequiredArgsConstructor;
import jakarta.validation.Valid;
import me.giangnguyen.attendancetracker.project.type.ProjectTag;
import me.giangnguyen.attendancetracker.project.dto.CreateProjectRequest;
import me.giangnguyen.attendancetracker.project.dto.UpdateProjectRequest;
import me.giangnguyen.attendancetracker.project.dto.ProjectListItem;
import me.giangnguyen.attendancetracker.project.dto.ProjectEditResponse;
import me.giangnguyen.attendancetracker.project.dto.ProjectOption;
import me.giangnguyen.attendancetracker.project.dto.ProjectResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/projects")
@RequiredArgsConstructor
public class ProjectController {
    private final ProjectService projectService;

    @GetMapping
    public ResponseEntity<List<ProjectListItem>> list(
            @RequestParam(name = "search", defaultValue = "") String search,
            @RequestParam(name = "tag", defaultValue = "ALL") ProjectTag tag) {
        return ResponseEntity.ok(projectService.list(search, tag));
    }

    @GetMapping("/options")
    public ResponseEntity<List<ProjectOption>> getProjectOptions() {
        return ResponseEntity.ok(projectService.getProjectOptions());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProjectResponse> get(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(projectService.get(id));
    }

    @PostMapping
    public ResponseEntity<ProjectResponse> create(
            @AuthenticationPrincipal UUID managerId, @Valid @RequestBody CreateProjectRequest request) {
        ProjectResponse project = projectService.create(managerId, request);
        return ResponseEntity.created(URI.create("/api/v1/projects/" + project.id())).body(project);
    }

    @GetMapping("/{id}/edit")
    public ProjectEditResponse getForEdit(@AuthenticationPrincipal UUID managerId, @PathVariable("id") UUID id) {
        return projectService.getForEdit(managerId, id);
    }

    @PutMapping("/{id}")
    public ResponseEntity<ProjectResponse> update(
            @AuthenticationPrincipal UUID managerId, @PathVariable("id") UUID id,
            @Valid @RequestBody UpdateProjectRequest request) {
        return ResponseEntity.ok(projectService.update(managerId, id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal UUID managerId, @PathVariable("id") UUID id) {
        projectService.delete(managerId, id);
        return ResponseEntity.noContent().build();
    }
}
