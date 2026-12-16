package me.giangnguyen.attendancetracker.project;

import me.giangnguyen.attendancetracker.attendance.AttendanceService;
import me.giangnguyen.attendancetracker.auth.token.TokenService;
import me.giangnguyen.attendancetracker.user.UserService;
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

import java.time.LocalTime;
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
             "shift":{"name":"Morning","workMode":"OFFICE","startTime":"08:00","endTime":"17:00"}}
            """;

    @Autowired TokenService tokens;
    @Autowired ProjectService service;
    @MockitoBean ProjectRepository projects;
    @MockitoBean ShiftRepository shifts;
    @MockitoBean UserService users;
    @MockitoBean AttendanceService attendance;
    private final UUID userId = UUID.randomUUID();
    private final UUID id = UUID.randomUUID();
    private MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void managerCanManageProjects() throws Exception {
        String token = "Bearer " + tokens.generateToken(userId, "MANAGER");
        Project project = new Project();
        project.setId(id);
        Shift shift = new Shift();
        shift.setWorkMode("OFFICE");
        shift.setStartTime(LocalTime.of(8, 0));
        shift.setEndTime(LocalTime.of(17, 0));
        shift.setName("Morning");
        project.getProjectShifts().add(new ProjectShift(project, shift));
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

    @ParameterizedTest
    @ValueSource(strings = {"EMPLOYEE", "FIELD_WORKER", "ADMIN"})
    void deniesEveryOperationForOtherRoles(String role) throws Exception {
        String token = "Bearer " + tokens.generateToken(userId, role);
        for (var request : List.of(get(URL), get(URL + "/{id}", id),
                post(URL).contentType(MediaType.APPLICATION_JSON).content(BODY),
                put(URL + "/{id}", id).contentType(MediaType.APPLICATION_JSON).content(BODY),
                delete(URL + "/{id}", id))) {
            mvc.perform(request.header("Authorization", token))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.errorCode").value("ACCESS_DENIED"));
        }
        verifyNoInteractions(projects, shifts, users, attendance);
    }

    @Test
    @WithMockUser(roles = "EMPLOYEE")
    void protectsDirectServiceCalls() {
        assertThrows(AccessDeniedException.class, service::list);
        verifyNoInteractions(projects);
    }

    @Test
    void requiresAuthentication() throws Exception {
        mvc.perform(get(URL)).andExpect(status().isUnauthorized());
    }
}
