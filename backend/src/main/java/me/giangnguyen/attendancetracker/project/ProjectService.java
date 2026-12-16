package me.giangnguyen.attendancetracker.project;

import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.attendance.AttendanceService;
import me.giangnguyen.attendancetracker.project.dto.ProjectRequest;
import me.giangnguyen.attendancetracker.project.dto.ShiftRequest;
import me.giangnguyen.attendancetracker.project.dto.ProjectResponse;
import me.giangnguyen.attendancetracker.project.dto.ShiftResponse;
import me.giangnguyen.attendancetracker.project.exception.InvalidShiftSelectionException;
import me.giangnguyen.attendancetracker.project.exception.ProjectNotFoundException;
import me.giangnguyen.attendancetracker.project.exception.ShiftInUseException;
import me.giangnguyen.attendancetracker.user.UserService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
@PreAuthorize("hasRole('MANAGER')")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProjectService {
    private final ProjectRepository projectRepository;
    private final ShiftRepository shiftRepository;
    private final UserService userService;
    private final AttendanceService attendanceService;

    public List<ProjectResponse> list() {
        return projectRepository.findAllByOrderByNameAsc().stream().map(this::toResponse).toList();
    }

    public ProjectResponse get(UUID id) {
        return toResponse(projectRepository.findById(id).orElseThrow(ProjectNotFoundException::new));
    }

    @Transactional
    public ProjectResponse create(UUID managerId, ProjectRequest request) {
        Project project = new Project();
        project.setCreatedBy(userService.getActiveUser(managerId));
        apply(project, request);
        return toResponse(projectRepository.save(project));
    }

    @Transactional
    public ProjectResponse update(UUID id, ProjectRequest request) {
        Project project = projectRepository.findForUpdateById(id).orElseThrow(ProjectNotFoundException::new);
        apply(project, request);
        return toResponse(project);
    }

    @Transactional
    public void delete(UUID id) {
        Project project = projectRepository.findForUpdateById(id).orElseThrow(ProjectNotFoundException::new);
        projectRepository.delete(project);
    }

    private void apply(Project project, ProjectRequest request) {
        List<Shift> selected = new ArrayList<>(shiftRepository.findAllById(request.shiftIds()));
        if (selected.size() != request.shiftIds().size()) {
            throw new InvalidShiftSelectionException();
        }

        var links = project.getProjectShifts();
        if (request.shift() != null) {
            Shift inline = links.stream().map(ProjectShift::getShift)
                    .filter(shift -> matches(shift, request.shift()))
                    .findFirst().orElseGet(() -> newShift(request.shift()));
            if (!selected.contains(inline)) selected.add(inline);
        }

        String mode = selected.getFirst().getWorkMode();
        if ((request.endDate() == null && !"OFFICE".equals(mode))
                || selected.stream().anyMatch(shift -> !mode.equals(shift.getWorkMode()))) {
            throw new InvalidShiftSelectionException();
        }

        // Keep existing links intact because users, requests and work days reference them.
        for (ProjectShift link : links) {
            if (!selected.contains(link.getShift())
                    && attendanceService.hasWorkDays(project.getId(), link.getShift().getId())) {
                throw new ShiftInUseException();
            }
        }
        links.removeIf(link -> !selected.contains(link.getShift()));
        // The composite foreign key requires old links to be gone before a mode change.
        boolean modeChanged = project.getId() != null && !mode.equals(project.getWorkMode());
        if (modeChanged) {
            projectRepository.flush();
        }
        project.setWorkMode(mode);
        if (modeChanged) {
            projectRepository.flush();
        }
        for (Shift shift : selected) {
            if (links.stream().noneMatch(link -> link.getShift().equals(shift))) {
                if (shift.getId() == null) shiftRepository.save(shift);
                links.add(new ProjectShift(project, shift));
            }
        }

        project.setName(request.name().strip());
        project.setLocation(request.location().strip());
        project.setStartDate(request.startDate());
        project.setEndDate(request.endDate());
    }

    private boolean matches(Shift shift, ShiftRequest input) {
        return input.name().strip().equals(shift.getName())
                && input.workMode().equals(shift.getWorkMode())
                && input.startTime().equals(shift.getStartTime())
                && input.endTime().equals(shift.getEndTime())
                && Objects.equals(input.breakStartTime(), shift.getBreakStartTime())
                && Objects.equals(input.breakEndTime(), shift.getBreakEndTime());
    }

    private Shift newShift(ShiftRequest input) {
        Shift shift = new Shift();
        shift.setName(input.name().strip());
        shift.setWorkMode(input.workMode());
        shift.setStartTime(input.startTime());
        shift.setEndTime(input.endTime());
        shift.setBreakStartTime(input.breakStartTime());
        shift.setBreakEndTime(input.breakEndTime());
        return shift;
    }

    private ShiftResponse toShiftResponse(Shift shift) {
        return new ShiftResponse(shift.getId(), shift.getName(), shift.getWorkMode(),
                shift.getStartTime(), shift.getEndTime(), shift.getBreakStartTime(), shift.getBreakEndTime());
    }

    private ProjectResponse toResponse(Project project) {
        var shifts = project.getProjectShifts().stream().map(ProjectShift::getShift)
                .sorted(Comparator.comparing(Shift::getStartTime).thenComparing(Shift::getName))
                .map(this::toShiftResponse).toList();
        return new ProjectResponse(project.getId(), project.getName(), project.getLocation(),
                project.getStartDate(), project.getEndDate(), shifts);
    }
}
