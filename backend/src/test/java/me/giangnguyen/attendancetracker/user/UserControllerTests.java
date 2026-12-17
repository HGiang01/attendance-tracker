package me.giangnguyen.attendancetracker.user;

import me.giangnguyen.attendancetracker.common.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import me.giangnguyen.attendancetracker.project.ShiftRepository;
import me.giangnguyen.attendancetracker.project.Project;
import me.giangnguyen.attendancetracker.project.Shift;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserControllerTests {
    private static final String PROFILE_URL = "/api/v1/users/me";
    private static final OffsetDateTime CREATED_AT = OffsetDateTime.parse("2026-01-01T00:00:00Z");
    private static final OffsetDateTime UPDATED_AT = OffsetDateTime.parse("2026-02-01T00:00:00Z");
    private final UUID userId = UUID.randomUUID();
    private final UserRepository userRepository = mock(UserRepository.class);
    private final User user = new User();
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        user.setId(userId);
        Project project = new Project();
        project.setId(UUID.randomUUID());
        user.setDefaultProject(project);
        Shift shift = new Shift();
        shift.setId(UUID.randomUUID());
        shift.setProject(project);
        project.getShifts().add(shift);
        user.setDefaultShift(shift);
        user.setFullName("Original Name");
        user.setEmail("user@example.com");
        user.setCitizenId("001234567890");
        user.setRole("EMPLOYEE");
        user.setIsActive(true);
        user.setCreatedAt(CREATED_AT);
        user.setUpdatedAt(UPDATED_AT);

        var service = new UserService(userRepository, mock(ShiftRepository.class), mock(PositionRepository.class));
        mockMvc = MockMvcBuilders.standaloneSetup(new UserController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();

        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(userId, null, AuthorityUtils.NO_AUTHORITIES));
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void returnsProfileForAuthenticatedUser() throws Exception {
        Position position = new Position();
        position.setId(UUID.randomUUID());
        user.setPosition(position);
        User manager = new User();
        manager.setId(UUID.randomUUID());
        user.setManager(manager);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        mockMvc.perform(get(PROFILE_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userId.toString()))
                .andExpect(jsonPath("$.email").value("user@example.com"))
                .andExpect(jsonPath("$.citizenId").value("001234567890"))
                .andExpect(jsonPath("$.positionId").value(position.getId().toString()))
                .andExpect(jsonPath("$.projectId").value(user.getDefaultProject().getId().toString()))
                .andExpect(jsonPath("$.shiftId").value(user.getDefaultShift().getId().toString()))
                .andExpect(jsonPath("$.managerId").value(manager.getId().toString()))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.updatedAt").exists())
                .andExpect(jsonPath("$.projects").doesNotExist())
                .andExpect(jsonPath("$.isActive").doesNotExist());
    }

    @Test
    void updatesEditableFieldsForAuthenticatedUser() throws Exception {
        when(userRepository.findForUpdateById(userId)).thenReturn(Optional.of(user));
        mockMvc.perform(multipart(HttpMethod.PATCH, PROFILE_URL)
                        .param("fullName", " Updated Name ")
                        .param("email", "updated@example.com")
                        .param("citizenId", "009876543210")
                        .param("phoneNumber", "+84 912 345 678")
                        .param("isActive", "false")
                        .param("createdAt", "2026-03-01T00:00:00Z")
                        .param("updatedAt", "2026-03-01T00:00:00Z")
                        .param("role", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Updated Name"))
                .andExpect(jsonPath("$.shiftId").value(user.getDefaultShift().getId().toString()))
                .andExpect(jsonPath("$.email").value("updated@example.com"))
                .andExpect(jsonPath("$.citizenId").value("009876543210"))
                .andExpect(jsonPath("$.phoneNumber").value("+84 912 345 678"))
                .andExpect(jsonPath("$.updatedAt").exists());

        assertEquals("EMPLOYEE", user.getRole());
        assertEquals(Boolean.TRUE, user.getIsActive());
        assertEquals(CREATED_AT, user.getCreatedAt());
        assertEquals(UPDATED_AT, user.getUpdatedAt());
    }

    @Test
    void clearsPhoneWithoutChangingName() throws Exception {
        user.setPhoneNumber("+84912345678");
        when(userRepository.findForUpdateById(userId)).thenReturn(Optional.of(user));

        mockMvc.perform(multipart(HttpMethod.PATCH, PROFILE_URL).param("phoneNumber", ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Original Name"))
                .andExpect(jsonPath("$.phoneNumber").doesNotExist());
    }

    @Test
    void rejectsInvalidProfile() throws Exception {
        mockMvc.perform(multipart(HttpMethod.PATCH, PROFILE_URL).param("fullName", " "))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(userRepository);
    }

    @Test
    void rejectsRequestsWithoutAnAuthenticatedUser() throws Exception {
        SecurityContextHolder.clearContext();
        mockMvc.perform(get(PROFILE_URL)).andExpect(status().isUnauthorized());
        verifyNoInteractions(userRepository);
    }

    @Test
    void rejectsNonUuidPrincipal() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        userId.toString(), null, AuthorityUtils.NO_AUTHORITIES));

        mockMvc.perform(get(PROFILE_URL)).andExpect(status().isUnauthorized());
        verifyNoInteractions(userRepository);
    }

    @Test
    void returnsNotFoundWhenProfileDoesNotExist() throws Exception {
        mockMvc.perform(get(PROFILE_URL))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("USER_NOT_FOUND"));
    }

    @Test
    void rejectsInactiveUser() throws Exception {
        user.setIsActive(false);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        mockMvc.perform(get(PROFILE_URL))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("USER_INACTIVE"));
    }
}
