package me.giangnguyen.attendancetracker.project;

import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.attendance.AttendanceService;
import me.giangnguyen.attendancetracker.project.dto.ProjectRequest;
import me.giangnguyen.attendancetracker.project.dto.ShiftRequest;
import me.giangnguyen.attendancetracker.project.dto.ProjectResponse;
import me.giangnguyen.attendancetracker.project.dto.ShiftResponse;
import me.giangnguyen.attendancetracker.project.exception.ProjectNotFoundException;
import me.giangnguyen.attendancetracker.project.exception.ShiftInUseException;
import me.giangnguyen.attendancetracker.user.UserService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
        project.setShift(new Shift());
        apply(project, request);

        shiftRepository.save(project.getShift());
        return toResponse(projectRepository.save(project));
    }

    @Transactional
    public ProjectResponse update(UUID id, ProjectRequest request) {
        Project project = projectRepository.findForUpdateById(id).orElseThrow(ProjectNotFoundException::new);
        if (changesSchedule(project.getShift(), request.shift()) && attendanceService.hasWorkDays(id)) {
            throw new ShiftInUseException();
        }

        apply(project, request);
        return toResponse(project);
    }

    @Transactional
    public void delete(UUID id) {
        Project project = projectRepository.findForUpdateById(id).orElseThrow(ProjectNotFoundException::new);
        Shift shift = project.getShift();
        projectRepository.delete(project);
        projectRepository.flush();
        shiftRepository.delete(shift);
    }

    private boolean changesSchedule(Shift shift, ShiftRequest input) {
        return !shift.getWorkMode().equals(input.workMode())
                || !shift.getStartTime().equals(input.startTime())
                || !shift.getEndTime().equals(input.endTime())
                || !Objects.equals(shift.getBreakStartTime(), input.breakStartTime())
                || !Objects.equals(shift.getBreakEndTime(), input.breakEndTime());
    }

    private void apply(Project project, ProjectRequest request) {
        project.setName(request.name().strip());
        project.setLocation(request.location().strip());
        project.setStartDate(request.startDate());
        project.setEndDate(request.endDate());
        project.setWorkMode(request.shift().workMode());

        Shift shift = project.getShift();
        ShiftRequest input = request.shift();
        shift.setName(input.name().strip());
        shift.setWorkMode(input.workMode());
        shift.setStartTime(input.startTime());
        shift.setEndTime(input.endTime());
        shift.setBreakStartTime(input.breakStartTime());
        shift.setBreakEndTime(input.breakEndTime());
    }

    private ProjectResponse toResponse(Project project) {
        Shift shift = project.getShift();
        ShiftResponse details = new ShiftResponse(shift.getId(), shift.getName(), shift.getWorkMode(),
                shift.getStartTime(), shift.getEndTime(), shift.getBreakStartTime(), shift.getBreakEndTime());
        return new ProjectResponse(project.getId(), project.getName(), project.getLocation(),
                project.getStartDate(), project.getEndDate(), details);
    }
}
