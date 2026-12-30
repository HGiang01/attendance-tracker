package me.giangnguyen.attendancetracker.project;

import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.audit.AuditService;
import me.giangnguyen.attendancetracker.audit.type.AuditAction;
import me.giangnguyen.attendancetracker.project.shift.Shift;
import me.giangnguyen.attendancetracker.project.type.ProjectTag;
import me.giangnguyen.attendancetracker.attendance.AttendanceService;
import me.giangnguyen.attendancetracker.project.dto.CreateProjectRequest;
import me.giangnguyen.attendancetracker.project.dto.CreateShiftRequest;
import me.giangnguyen.attendancetracker.project.dto.UpdateProjectRequest;
import me.giangnguyen.attendancetracker.project.dto.UpdateShiftRequest;
import me.giangnguyen.attendancetracker.project.dto.ProjectRequest;
import me.giangnguyen.attendancetracker.project.dto.ProjectListItem;
import me.giangnguyen.attendancetracker.project.dto.ProjectOption;
import me.giangnguyen.attendancetracker.project.dto.ProjectEditResponse;
import me.giangnguyen.attendancetracker.project.dto.ProjectResponse;
import me.giangnguyen.attendancetracker.project.dto.ShiftRequest;
import me.giangnguyen.attendancetracker.project.dto.ShiftResponse;
import me.giangnguyen.attendancetracker.project.exception.InvalidShiftSelectionException;
import me.giangnguyen.attendancetracker.project.exception.ProjectNotFoundException;
import me.giangnguyen.attendancetracker.project.exception.ProjectHasAttendanceException;
import me.giangnguyen.attendancetracker.user.UserService;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProjectService {
    private final ProjectRepository projectRepository;
    private final UserService userService;
    private final AttendanceService attendanceService;
    private final AuditService auditService;

    @Cacheable(cacheNames = "projectOptions", unless = "#result.isEmpty()")
    public List<ProjectOption> getProjectOptions() {
        return projectRepository.findAllByOrderByNameAsc().stream()
                .map(project -> new ProjectOption(project.getId(), project.getName(),
                        project.getShifts().stream()
                                .map(shift -> new ProjectOption.ShiftOption(shift.getId(), shift.getName(),
                                        shift.getStartTime(), shift.getEndTime(), shift.getWorkingDays()))
                                .toList()))
                .toList();
    }

    @PreAuthorize("isAuthenticated()")
    public List<ProjectListItem> list(String search, ProjectTag tag) {
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        // Treat SQL pattern characters in user input as literal text.
        String keyword = search.strip().replace("!", "!!").replace("%", "!%").replace("_", "!_");

        return projectRepository.search(keyword, tag.name(), today)
                .stream().map(this::toProjectListItem).toList();
    }

    private ProjectListItem toProjectListItem(Project project) {
        var creator = project.getCreatedBy();
        return new ProjectListItem(toProjectResponse(project),
                creator == null ? null : creator.getId(),
                creator == null ? null : creator.getFullName(),
                project.getCreatedAt(), project.getUpdatedAt());
    }

    @PreAuthorize("isAuthenticated()")
    public ProjectResponse get(UUID id) {
        Project project = projectRepository.findById(id).orElseThrow(ProjectNotFoundException::new);
        return toProjectResponse(project);
    }

    @PreAuthorize("hasRole('MANAGER')")
    public ProjectEditResponse getForEdit(UUID managerId, UUID id) {
        Project project = projectRepository.findById(id).orElseThrow(ProjectNotFoundException::new);
        requireCreator(project, managerId);
        return new ProjectEditResponse(toProjectResponse(project), attendanceService.hasAttendanceForProject(id));
    }

    private void requireCreator(Project project, UUID managerId) {
        if (project.getCreatedBy() == null || !project.getCreatedBy().getId().equals(managerId)) {
            throw new AccessDeniedException("Only the project creator can modify this project");
        }
    }

    @PreAuthorize("hasRole('MANAGER')")
    @Transactional
    @CacheEvict(cacheNames = "projectOptions", allEntries = true)
    public ProjectResponse create(UUID managerId, CreateProjectRequest request) {
        Project project = new Project();
        project.setCreatedBy(userService.getActiveUser(managerId));
        copyProjectFields(project, request);
        createShifts(project, request.shifts());

        ProjectResponse created = toProjectResponse(projectRepository.save(project));
        auditService.recordChange(project.getCreatedBy(), AuditAction.PROJECT_CREATED, created.id(), created.name(),
                Map.of(), auditValues(created));
        return created;
    }

    @PreAuthorize("hasRole('MANAGER')")
    @Transactional
    @CacheEvict(cacheNames = "projectOptions", allEntries = true)
    public ProjectResponse update(UUID managerId, UUID id, UpdateProjectRequest request) {
        Project project = projectRepository.findForUpdateById(id).orElseThrow(ProjectNotFoundException::new);
        requireCreator(project, managerId);
        Map<String, String> previousValues = auditValues(toProjectResponse(project));

        if (attendanceService.hasAttendanceForProject(id)) {
            extendProjectAfterAttendance(project, request);
        } else {
            updateShifts(project, request.shifts());
            copyProjectFields(project, request);
            // Newly added shifts need generated IDs in the response.
            projectRepository.flush();
        }

        ProjectResponse updated = toProjectResponse(project);
        if (!auditValues(updated).equals(previousValues)) {
            auditService.recordChange(project.getCreatedBy(), AuditAction.PROJECT_UPDATED, id, updated.name(),
                    previousValues, auditValues(updated));
        }
        return updated;
    }

    @PreAuthorize("hasRole('MANAGER')")
    @Transactional
    @CacheEvict(cacheNames = "projectOptions", allEntries = true)
    public void delete(UUID managerId, UUID id) {
        Project project = projectRepository.findForUpdateById(id).orElseThrow(ProjectNotFoundException::new);
        requireCreator(project, managerId);
        if (attendanceService.hasAttendanceForProject(id)) {
            throw new ProjectHasAttendanceException();
        }
        auditService.recordChange(project.getCreatedBy(), AuditAction.PROJECT_DELETED, id, project.getName(),
                auditValues(toProjectResponse(project)), Map.of());
        projectRepository.delete(project);
    }

    private void extendProjectAfterAttendance(Project project, UpdateProjectRequest request) {
        boolean laterEndDate = project.getEndDate() != null && request.endDate() != null
                && request.endDate().isAfter(project.getEndDate());
        boolean sameDetails = project.getName().equals(request.name().strip())
                && project.getLocation().equals(request.location().strip())
                && project.getStartDate().equals(request.startDate());

        if (!laterEndDate || !sameDetails || !hasSameShifts(project, request.shifts())) {
            throw new ProjectHasAttendanceException();
        }
        project.setEndDate(request.endDate());
    }

    // Shift order is irrelevant, but IDs and all shift fields must match.
    private boolean hasSameShifts(Project project, List<UpdateShiftRequest> requests) {
        if (project.getShifts().size() != requests.size()) {
            return false;
        }

        var current = new HashSet<UpdateShiftRequest>();
        for (Shift shift : project.getShifts()) {
            current.add(new UpdateShiftRequest(shift.getId(), shift.getName(), shift.getStartTime(),
                    shift.getEndTime(), shift.getBreakStartTime(), shift.getBreakEndTime(),
                    java.util.Set.copyOf(shift.getWorkingDays())));
        }
        return current.equals(new HashSet<>(requests));
    }

    private void copyProjectFields(Project project, ProjectRequest request) {
        project.setName(request.name().strip());
        project.setLocation(request.location().strip());
        project.setStartDate(request.startDate());
        project.setEndDate(request.endDate());
    }

    private void createShifts(Project project, List<CreateShiftRequest> requests) {
        validateUniqueShiftNames(requests);
        for (CreateShiftRequest request : requests) {
            addShift(project, request);
        }
    }

    private void updateShifts(Project project, List<UpdateShiftRequest> requests) {
        validateUniqueShiftNames(requests);

        List<Shift> shiftsToAdd = new ArrayList<>();
        List<Shift> shiftsToUpdate = new ArrayList<>();
        List<Shift> shiftsToRemove = new ArrayList<>();

        Map<UUID, Shift> currentShiftsById = new HashMap<>();
        for (Shift shift : project.getShifts()) {
            currentShiftsById.put(shift.getId(), shift);
        }

        Map<UUID, UpdateShiftRequest> updatesById = new HashMap<>();
        for (UpdateShiftRequest request : requests) {
            if (request.id() == null) {
                Shift newShift = new Shift();
                newShift.setProject(project);
                copyShiftFields(newShift, request);
                shiftsToAdd.add(newShift);
                continue;
            }

            Shift currentShift = currentShiftsById.get(request.id());
            if (currentShift == null || updatesById.containsKey(request.id())) {
                throw new InvalidShiftSelectionException();
            }

            shiftsToUpdate.add(currentShift);
            updatesById.put(request.id(), request);
        }

        for (Shift shift : project.getShifts()) {
            if (!updatesById.containsKey(shift.getId())) {
                shiftsToRemove.add(shift);
            }
        }

        if (!shiftsToRemove.isEmpty()) {
            project.getShifts().removeAll(shiftsToRemove);
            // Release deleted names before renaming or adding shifts.
            projectRepository.flush();
        }

        for (Shift shift : shiftsToUpdate) {
            copyShiftFields(shift, updatesById.get(shift.getId()));
        }

        project.getShifts().addAll(shiftsToAdd);
    }

    private void validateUniqueShiftNames(List<? extends ShiftRequest> requests) {
        var names = new HashSet<String>();
        for (ShiftRequest request : requests) {
            if (!names.add(request.name().strip())) {
                throw new InvalidShiftSelectionException();
            }
        }
    }

    private void addShift(Project project, ShiftRequest request) {
        Shift shift = new Shift();
        shift.setProject(project);
        copyShiftFields(shift, request);
        project.getShifts().add(shift);
    }

    private void copyShiftFields(Shift shift, ShiftRequest input) {
        shift.setName(input.name().strip());
        shift.setStartTime(input.startTime());
        shift.setEndTime(input.endTime());
        shift.setBreakStartTime(input.breakStartTime());
        shift.setBreakEndTime(input.breakEndTime());
        shift.setWorkingDays(input.workingDays().stream().sorted().toList());
    }

    private Map<String, String> auditValues(ProjectResponse project) {
        // HashMap accepts a missing end date.
        Map<String, String> values = new HashMap<>();
        values.put("name", project.name());
        values.put("location", project.location());
        values.put("startDate", project.startDate().toString());
        values.put("endDate", project.endDate() == null ? null : project.endDate().toString());
        values.put("shifts", project.shifts().stream().map(this::describeShift).collect(Collectors.joining("; ")));
        return values;
    }

    // Example: Morning 08:00–17:00 (12:00–13:00) [1, 2, 3, 4, 5]
    private String describeShift(ShiftResponse shift) {
        String breakTime = shift.breakStartTime() == null
                ? "" : " (" + shift.breakStartTime() + "–" + shift.breakEndTime() + ")";
        return shift.name() + " " + shift.startTime() + "–" + shift.endTime() + breakTime + " " + shift.workingDays();
    }

    private ShiftResponse toShiftResponse(Shift shift) {
        return new ShiftResponse(shift.getId(), shift.getName(),
                shift.getStartTime(), shift.getEndTime(), shift.getBreakStartTime(), shift.getBreakEndTime(),
                shift.getWorkingDays());
    }

    private ProjectResponse toProjectResponse(Project project) {
        var shifts = project.getShifts().stream()
                .sorted(Comparator.comparing(Shift::getStartTime).thenComparing(Shift::getName))
                .map(this::toShiftResponse).toList();
        return new ProjectResponse(project.getId(), project.getName(), project.getLocation(),
                project.getStartDate(), project.getEndDate(), shifts);
    }
}
