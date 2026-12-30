package me.giangnguyen.attendancetracker.project;

import me.giangnguyen.attendancetracker.audit.AuditService;
import me.giangnguyen.attendancetracker.project.shift.Shift;
import me.giangnguyen.attendancetracker.attendance.AttendanceService;
import me.giangnguyen.attendancetracker.auth.token.TokenService;
import me.giangnguyen.attendancetracker.user.UserService;
import me.giangnguyen.attendancetracker.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class ProjectSecurityTests {
    private static final String URL = "/api/v1/projects";
    private static final String BODY = """
            {"name":"Test","location":"Office","startDate":"2026-12-01",
             "shifts":[{"name":"Morning","workingDays":[1,3,5],"startTime":"08:00","endTime":"17:00"}]}
            """;

    @Autowired TokenService tokens;
    @Autowired ProjectService service;
    @MockitoBean ProjectRepository projects;
    @MockitoBean UserService users;
    @MockitoBean AuditService auditService;
    @MockitoBean AttendanceService attendance;
    private final UUID userId = UUID.randomUUID();
    private final UUID id = UUID.randomUUID();
    private MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private Project sampleProject() {
        Project project = new Project();
        project.setId(id);
        User manager = new User();
        manager.setId(userId);
        project.setCreatedBy(manager);
        project.setName("Test");
        project.setLocation("Office");
        project.setStartDate(LocalDate.of(2026, 12, 1));
        Shift shift = new Shift();
        shift.setWorkingDays(java.util.List.of(1, 3, 5));
        shift.setStartTime(LocalTime.of(8, 0));
        shift.setEndTime(LocalTime.of(17, 0));
        shift.setName("Morning");
        shift.setProject(project);
        project.getShifts().add(shift);
        return project;
    }

    @Test
    void managerCanManageProjects() throws Exception {
        String token = "Bearer " + tokens.generateToken(userId, "MANAGER");
        Project project = sampleProject();
        when(projects.findById(id)).thenReturn(Optional.of(project));
        when(projects.findForUpdateById(id)).thenReturn(Optional.of(project));
        when(projects.save(any(Project.class))).thenReturn(project);

        mvc.perform(get(URL).header("Authorization", token)).andExpect(status().isOk());
        mvc.perform(get(URL + "/{id}", id).header("Authorization", token)).andExpect(status().isOk());
        mvc.perform(post(URL).header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated());
        verify(users).getActiveUser(userId);
        mvc.perform(put(URL + "/{id}", id).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk());
        mvc.perform(delete(URL + "/{id}", id).header("Authorization", token)).andExpect(status().isNoContent());
    }

    @Test
    void deniesManagersWhoDidNotCreateTheProject() throws Exception {
        Project project = sampleProject();
        when(projects.findById(id)).thenReturn(Optional.of(project));
        when(projects.findForUpdateById(id)).thenReturn(Optional.of(project));
        String token = "Bearer " + tokens.generateToken(UUID.randomUUID(), "MANAGER");
        for (var request : List.of(get(URL + "/{id}/edit", id),
                put(URL + "/{id}", id).contentType(MediaType.APPLICATION_JSON).content(BODY),
                delete(URL + "/{id}", id))) {
            mvc.perform(request.header("Authorization", token)).andExpect(status().isForbidden());
        }
        verifyNoInteractions(attendance);
        verify(projects, never()).delete(any());
    }

    @Test
    void creatorCannotDeleteAttendanceHistory() throws Exception {
        Project project = sampleProject();
        when(projects.findById(id)).thenReturn(Optional.of(project));
        when(projects.findForUpdateById(id)).thenReturn(Optional.of(project));
        when(attendance.hasAttendanceForProject(id)).thenReturn(true);
        String token = "Bearer " + tokens.generateToken(userId, "MANAGER");
        mvc.perform(get(URL + "/{id}/edit", id).header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.hasAttendance").value(true));
        mvc.perform(delete(URL + "/{id}", id).header("Authorization", token)).andExpect(status().isConflict());
        verify(projects, never()).delete(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"EMPLOYEE", "FIELD_WORKER", "ADMIN"})
    void allowsReadsButDeniesWritesForOtherRoles(String role) throws Exception {
        String token = "Bearer " + tokens.generateToken(userId, role);
        when(projects.findById(id)).thenReturn(Optional.of(sampleProject()));
        mvc.perform(get(URL).header("Authorization", token)).andExpect(status().isOk());
        mvc.perform(get(URL + "/{id}", id).header("Authorization", token)).andExpect(status().isOk());

        for (var request : List.of(
                post(URL).contentType(MediaType.APPLICATION_JSON).content(BODY),
                put(URL + "/{id}", id).contentType(MediaType.APPLICATION_JSON).content(BODY),
                delete(URL + "/{id}", id))) {
            mvc.perform(request.header("Authorization", token))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.errorCode").value("ACCESS_DENIED"));
        }
        verify(projects, never()).findForUpdateById(any());
        verifyNoInteractions(users, attendance);
    }

    @Test
    @WithMockUser(roles = "EMPLOYEE")
    void protectsDirectServiceCalls() {
        assertThrows(AccessDeniedException.class, () -> service.create(userId, null));
        assertThrows(AccessDeniedException.class, () -> service.update(userId, id, null));
        assertThrows(AccessDeniedException.class, () -> service.delete(userId, id));
        verifyNoInteractions(projects);
    }

    @Test
    @WithMockUser
    void combinesSearchWithOneTag() throws Exception {
        mvc.perform(get(URL).param("search", " Office ").param("tag", "ACTIVE"))
                .andExpect(status().isOk());
        verify(projects).search(eq("Office"), eq("ACTIVE"), any());

        mvc.perform(get(URL).param("tag", "ACTIVE,ENDED")).andExpect(status().isBadRequest());
        mvc.perform(get(URL).param("tag", "INVALID")).andExpect(status().isBadRequest());
    }

    @Test
    void anonymousUsersCannotReadOrModifyProjects() throws Exception {
        mvc.perform(get(URL)).andExpect(status().isUnauthorized());
        mvc.perform(get(URL + "/{id}", id)).andExpect(status().isUnauthorized());
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized());
        mvc.perform(put(URL + "/{id}", id).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized());
        mvc.perform(delete(URL + "/{id}", id)).andExpect(status().isUnauthorized());
        verifyNoInteractions(projects, users, attendance);
    }

    @Test
    @WithMockUser
    void authenticatedUsersCanReadFullProjectsAndShifts() throws Exception {
        Project project = sampleProject();
        when(projects.search(anyString(), anyString(), any())).thenReturn(List.of(project));
        when(projects.findById(id)).thenReturn(Optional.of(project));
        var creator = new me.giangnguyen.attendancetracker.user.User();
        creator.setId(userId);
        creator.setFullName("Test Manager");
        project.setCreatedBy(creator);
        project.setCreatedAt(OffsetDateTime.parse("2026-01-01T18:30:00Z"));
        project.setUpdatedAt(OffsetDateTime.parse("2026-02-03T08:15:00Z"));

        mvc.perform(get(URL))
                .andExpect(jsonPath("$[0].createdById").value(userId.toString()))
                .andExpect(jsonPath("$[0].createdByFullName").value("Test Manager"))
                .andExpect(jsonPath("$[0].createdAt").value("2026-01-01T18:30:00Z"))
                .andExpect(jsonPath("$[0].updatedAt").value("2026-02-03T08:15:00Z"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].location").value("Office"))
                .andExpect(jsonPath("$[0].shifts[0].name").value("Morning"));

        mvc.perform(get(URL + "/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.startDate").value("2026-12-01"))
                .andExpect(jsonPath("$.shifts[0].startTime").exists());
    }
}
