package me.giangnguyen.attendancetracker.project;

import lombok.RequiredArgsConstructor;
import jakarta.validation.Valid;
import me.giangnguyen.attendancetracker.project.dto.CreateProjectRequest;
import me.giangnguyen.attendancetracker.project.dto.UpdateProjectRequest;
import me.giangnguyen.attendancetracker.project.dto.ProjectListItem;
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

    @PutMapping("/{id}")
    public ResponseEntity<ProjectResponse> update(
            @PathVariable("id") UUID id, @Valid @RequestBody UpdateProjectRequest request) {
        return ResponseEntity.ok(projectService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable("id") UUID id) {
        projectService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
