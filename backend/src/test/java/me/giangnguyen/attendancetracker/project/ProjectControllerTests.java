package me.giangnguyen.attendancetracker.project;

import me.giangnguyen.attendancetracker.audit.AuditService;
import me.giangnguyen.attendancetracker.project.shift.Shift;
import me.giangnguyen.attendancetracker.attendance.AttendanceService;
import me.giangnguyen.attendancetracker.common.exception.GlobalExceptionHandler;
import me.giangnguyen.attendancetracker.user.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import me.giangnguyen.attendancetracker.user.User;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ProjectControllerTests {
    private static final String URL = "/api/v1/projects";
    private static final String BODY = """
            {"name":"Project","location":"Office","startDate":"2026-12-01",
             "shifts":[{"name":"Morning","workingDays":[1,3,5],"startTime":"08:00","endTime":"17:00",
                      "breakStartTime":"12:00","breakEndTime":"13:00"}]}
            """;
    private final UUID managerId = UUID.randomUUID();

    @BeforeEach
    void authenticateCreator() {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(managerId, null));
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    private final ProjectRepository projects = mock(ProjectRepository.class);
    private final AttendanceService attendance = mock(AttendanceService.class);
    private final ProjectService service = new ProjectService(projects, mock(UserService.class), attendance,
            mock(AuditService.class));
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new ProjectController(service))
            .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
            .setControllerAdvice(new GlobalExceptionHandler()).build();

    @Test
    void listsProjectOptionsWithShiftTimes() throws Exception {
        Shift shift = new Shift();
        shift.setName("Morning");
        shift.setStartTime(LocalTime.of(8, 15));
        shift.setEndTime(LocalTime.of(17, 15));
        Project project = new Project();
        project.setName("Site");
        project.setShifts(java.util.List.of(shift));
        when(projects.findAllByOrderByNameAsc()).thenReturn(java.util.List.of(project));
        mvc.perform(get(URL + "/options")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Site"))
                .andExpect(jsonPath("$[0].shifts[0].startTime").value("08:15:00"));
    }

    @Test
    void rejectsUpdateWithNoShifts() throws Exception {
        String body = """
                {"name":"Project","location":"Office","startDate":"2026-12-01",
                 "shifts":[]}
                """;

        mvc.perform(put(URL + "/{id}", UUID.randomUUID()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(projects, attendance);
    }

    @Test
    void rejectsInvalidDatesAndBreaksBeforeSaving() throws Exception {
        for (String body : new String[]{
                BODY.replace("17:00", "07:00"),
                BODY.replace("13:00", "18:00"),
                BODY.replace("\"12:00\"", "null"),
                BODY.replace("\"location\"", "\"endDate\":\"2026-11-30\",\"location\"")
        }) {
            mvc.perform(put(URL + "/{id}", UUID.randomUUID()).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
            mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(projects);
    }

    @Test
    void returnsNotFoundForMissingProject() throws Exception {
        mvc.perform(get(URL + "/{id}", UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("PROJECT_NOT_FOUND"));
    }

    private Project projectWithMorningShift(UUID id) {
        Project project = new Project();
        project.setId(id);
        User manager = new User();
        manager.setId(managerId);
        project.setCreatedBy(manager);
        project.setName("Project");
        project.setLocation("Office");
        project.setStartDate(LocalDate.of(2026, 12, 1));
        project.setEndDate(LocalDate.of(2026, 12, 31));
        Shift shift = new Shift();
        shift.setId(UUID.randomUUID());
        shift.setWorkingDays(java.util.List.of(1, 3, 5));
        shift.setStartTime(LocalTime.of(8, 0));
        shift.setEndTime(LocalTime.of(17, 0));
        shift.setBreakStartTime(LocalTime.NOON);
        shift.setBreakEndTime(LocalTime.of(13, 0));
        shift.setName("Morning");
        shift.setProject(project);
        project.getShifts().add(shift);
        return project;
    }

    @Test
    void allowsUpdatesBeforeFirstCheckIn() throws Exception {
        UUID id = UUID.randomUUID();
        when(projects.findForUpdateById(id)).thenReturn(Optional.of(projectWithMorningShift(id)));

        mvc.perform(put(URL + "/{id}", id).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Project"))
                .andExpect(jsonPath("$.shifts[0].name").value("Morning"));
        verify(attendance).hasAttendanceForProject(id);
    }

    private String extension(Project project) {
        UUID shiftId = project.getShifts().getFirst().getId();
        return BODY.replace("\"shifts\":[{", "\"endDate\":\"2027-01-31\",\"shifts\":[{\"id\":\"" + shiftId + "\",");
    }

    @Test
    void allowsOnlyLaterEndDateAfterFirstCheckIn() throws Exception {
        UUID id = UUID.randomUUID();
        Project project = projectWithMorningShift(id);
        when(projects.findForUpdateById(id)).thenReturn(Optional.of(project));
        when(attendance.hasAttendanceForProject(id)).thenReturn(true);
        String body = extension(project);

        for (String invalid : new String[]{
                body.replace("2027-01-31", "2026-12-31"),
                body.replace("2027-01-31", "2026-12-30"),
                body.replace("\"2027-01-31\"", "null"),
                body.replace("Project", "Renamed"),
                body.replace("Office", "Other"),
                body.replace("2026-12-01", "2026-12-02"),
                body.replace("Morning", "Day"),
                body.replace("08:00", "09:00"),
                body.replace(project.getShifts().getFirst().getId().toString(), UUID.randomUUID().toString())
        }) {
            mvc.perform(put(URL + "/{id}", id).contentType(MediaType.APPLICATION_JSON).content(invalid))
                    .andExpect(status().isConflict());
        }

        mvc.perform(put(URL + "/{id}", id).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.endDate").value("2027-01-31"))
                .andExpect(jsonPath("$.workMode").doesNotExist());
    }

    @Test
    void cannotLimitAnOpenEndedProjectAfterAttendance() throws Exception {
        UUID id = UUID.randomUUID();
        Project project = projectWithMorningShift(id);
        project.setEndDate(null);
        when(projects.findForUpdateById(id)).thenReturn(Optional.of(project));
        when(attendance.hasAttendanceForProject(id)).thenReturn(true);
        mvc.perform(put(URL + "/{id}", id).contentType(MediaType.APPLICATION_JSON).content(extension(project)))
                .andExpect(status().isConflict());
    }

    @Test
    void rejectsProjectAndShiftEditsAfterFirstCheckIn() throws Exception {
        UUID id = UUID.randomUUID();
        Project project = projectWithMorningShift(id);
        project.setName("Original");
        when(projects.findForUpdateById(id)).thenReturn(Optional.of(project));
        when(attendance.hasAttendanceForProject(id)).thenReturn(true);

        for (String body : new String[]{BODY, BODY.replace("08:00", "09:00")}) {
            mvc.perform(put(URL + "/{id}", id).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.errorCode").value("PROJECT_HAS_ATTENDANCE"));
        }
        verify(attendance, times(2)).hasAttendanceForProject(id);
        verify(projects, never()).flush();
    }
}
