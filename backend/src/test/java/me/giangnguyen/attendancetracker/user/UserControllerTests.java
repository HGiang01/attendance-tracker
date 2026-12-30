package me.giangnguyen.attendancetracker.user;

import me.giangnguyen.attendancetracker.audit.AuditService;
import me.giangnguyen.attendancetracker.common.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import me.giangnguyen.attendancetracker.project.shift.ShiftRepository;
import me.giangnguyen.attendancetracker.project.Project;
import me.giangnguyen.attendancetracker.project.shift.Shift;
import org.springframework.http.HttpMethod;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.security.authorization.method.AuthorizationManagerBeforeMethodInterceptor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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

        var service = new UserService(userRepository, mock(ShiftRepository.class),
                mock(PositionRepository.class), mock(AuditService.class));
        ProxyFactory proxy = new ProxyFactory(service);
        proxy.addAdvisor(AuthorizationManagerBeforeMethodInterceptor.preAuthorize());
        mockMvc = MockMvcBuilders.standaloneSetup(new UserController((UserService) proxy.getProxy()))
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
    void requiresManagerForPendingUserOperations() throws Exception {
        mockMvc.perform(get("/api/v1/users/pending")).andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/v1/users/{id}/activate", userId)).andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/v1/users/{id}/reject", userId)).andExpect(status().isForbidden());
        verifyNoInteractions(userRepository);
    }

    private UUID signInAsManager() {
        UUID managerId = UUID.randomUUID();
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(managerId, null,
                        AuthorityUtils.createAuthorityList("ROLE_MANAGER")));
        user.setIsActive(false);
        return managerId;
    }

    @Test
    void listsPendingUsersForCurrentManager() throws Exception {
        UUID managerId = signInAsManager();
        Position position = new Position();
        position.setName("Engineer");
        position.setLevel((short) 0);
        user.setPosition(position);
        User manager = new User();
        manager.setId(managerId);
        manager.setFullName("Team Lead");
        user.setManager(manager);
        user.setDefaultWorkMode("OFFICE");
        user.getDefaultProject().setName("Head Office");
        user.getDefaultProject().setLocation("Hanoi");
        user.getDefaultProject().setStartDate(LocalDate.of(2026, 1, 1));
        user.getDefaultProject().setEndDate(LocalDate.of(2026, 12, 31));
        user.getDefaultShift().setName("Morning");
        user.getDefaultShift().setStartTime(LocalTime.of(8, 0));
        user.getDefaultShift().setEndTime(LocalTime.of(12, 0));
        user.getDefaultShift().setBreakStartTime(LocalTime.of(10, 0));
        user.getDefaultShift().setBreakEndTime(LocalTime.of(10, 15));
        when(userRepository.findPendingUsers(managerId)).thenReturn(List.of(user));

        mockMvc.perform(get("/api/v1/users/pending"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(userId.toString()))
                .andExpect(jsonPath("$[0].manager.id").value(managerId.toString()))
                .andExpect(jsonPath("$[0].personal.email").value(user.getEmail()))
                .andExpect(jsonPath("$[0].project.id").value(user.getDefaultProject().getId().toString()))
                .andExpect(jsonPath("$[0].shift.id").value(user.getDefaultShift().getId().toString()))
                .andExpect(jsonPath("$[0].positionName").doesNotHaveJsonPath())
                .andExpect(jsonPath("$[0].position.name").value("Engineer"))
                .andExpect(jsonPath("$[0].position.level").value(0))
                .andExpect(jsonPath("$[0].manager.fullName").value("Team Lead"))
                .andExpect(jsonPath("$[0].work.mode").value("OFFICE"))
                .andExpect(jsonPath("$[0].project.name").value("Head Office"))
                .andExpect(jsonPath("$[0].project.location").value("Hanoi"))
                .andExpect(jsonPath("$[0].project.startDate").value("2026-01-01"))
                .andExpect(jsonPath("$[0].project.endDate").value("2026-12-31"))
                .andExpect(jsonPath("$[0].shift.name").value("Morning"))
                .andExpect(jsonPath("$[0].shift.startTime").value("08:00:00"))
                .andExpect(jsonPath("$[0].shift.endTime").value("12:00:00"))
                .andExpect(jsonPath("$[0].shift.breakStartTime").value("10:00:00"))
                .andExpect(jsonPath("$[0].shift.breakEndTime").value("10:15:00"))
                .andExpect(jsonPath("$[0].createdAt").exists())
                .andExpect(jsonPath("$[0].updatedAt").doesNotHaveJsonPath())
                .andExpect(jsonPath("$[0].updated_at").doesNotHaveJsonPath())
                .andExpect(jsonPath("$[0].work.role").value("EMPLOYEE"))
                .andExpect(jsonPath("$[0].passwordHash").doesNotExist());
    }

    @Test
    void activatesPendingUser() throws Exception {
        UUID managerId = signInAsManager();
        when(userRepository.findPendingUserForUpdate(userId, managerId)).thenReturn(Optional.of(user));

        mockMvc.perform(patch("/api/v1/users/{id}/activate", userId)).andExpect(status().isNoContent());
        assertEquals(true, user.getIsActive());
        verify(userRepository).deleteAllByAccount(user.getEmail(), user.getCitizenId());
    }

    @Test
    void rejectsPendingUserWithoutActivatingIt() throws Exception {
        UUID managerId = signInAsManager();
        when(userRepository.findPendingUserForUpdate(userId, managerId)).thenReturn(Optional.of(user));

        mockMvc.perform(patch("/api/v1/users/{id}/reject", userId)).andExpect(status().isNoContent());
        assertEquals(false, user.getIsActive());
        verify(userRepository).deleteAllByAccount(user.getEmail(), user.getCitizenId());
    }

    @Test
    void hidesUsersOutsideManagersPendingList() throws Exception {
        signInAsManager();
        mockMvc.perform(patch("/api/v1/users/{id}/activate", userId)).andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/v1/users/{id}/reject", userId)).andExpect(status().isNotFound());
    }

    @Test
    void blocksDuplicateAtActivation() throws Exception {
        UUID managerId = signInAsManager();
        when(userRepository.findPendingUserForUpdate(userId, managerId)).thenReturn(Optional.of(user));
        when(userRepository.existsActiveAccount(user.getEmail(), user.getCitizenId(), null)).thenReturn(true);

        mockMvc.perform(patch("/api/v1/users/{id}/activate", userId)).andExpect(status().isConflict());
        assertEquals(false, user.getIsActive());
        verify(userRepository).findPendingUserForUpdate(userId, managerId);
        verify(userRepository).existsActiveAccount(user.getEmail(), user.getCitizenId(), null);
        verifyNoMoreInteractions(userRepository);
    }

    @Test
    void returnsProfileForAuthenticatedUser() throws Exception {
        Position position = new Position();
        position.setName("Engineer");
        user.getDefaultProject().setName("Office");
        user.getDefaultShift().setName("Morning");
        position.setId(UUID.randomUUID());
        user.setPosition(position);
        User manager = new User();
        manager.setFullName("Team Lead");
        manager.setId(UUID.randomUUID());
        user.setManager(manager);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        mockMvc.perform(get(PROFILE_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.positionName").value("Engineer"))
                .andExpect(jsonPath("$.managerName").value("Team Lead"))
                .andExpect(jsonPath("$.projectName").value("Office"))
                .andExpect(jsonPath("$.shiftName").value("Morning"))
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
