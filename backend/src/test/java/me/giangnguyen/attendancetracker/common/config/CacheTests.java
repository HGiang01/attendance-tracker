package me.giangnguyen.attendancetracker.common.config;

import me.giangnguyen.attendancetracker.form.FormService;
import me.giangnguyen.attendancetracker.project.ProjectRepository;
import me.giangnguyen.attendancetracker.support.AdminTestUsers;
import me.giangnguyen.attendancetracker.user.PositionRepository;
import me.giangnguyen.attendancetracker.user.UserService;
import me.giangnguyen.attendancetracker.user.dto.UpdateProfileRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.Advised;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.cache.interceptor.CacheInterceptor;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.test.context.TestSecurityContextHolder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.interceptor.TransactionInterceptor;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestPropertySource(properties = "spring.cache.type=redis")
class CacheTests extends AdminTestUsers {
    @Autowired CacheManager cacheManager;
    @Autowired FormService formService;
    @Autowired UserService userService;
    @MockitoSpyBean ProjectRepository projectRepository;
    @MockitoSpyBean PositionRepository positionRepository;

    @BeforeEach
    @AfterEach
    void clearCaches() {
        cacheManager.getCacheNames().forEach(name -> cacheManager.getCache(name).clear());
    }

    private String read(MockHttpServletRequestBuilder request) throws Exception {
        return call(director, "MANAGER", request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    @Test
    void emptyListsAreNotCached() throws Exception {
        doReturn(List.of()).when(projectRepository).findAllByOrderByNameAsc();
        doReturn(List.of()).when(positionRepository).findSignupPositions();

        String empty = read(get("/api/v1/auth/signup-options"));
        assertTrue(empty.contains("\"positions\":[]") && empty.contains("\"projects\":[]"), empty);

        reset(projectRepository, positionRepository);
        String filled = read(get("/api/v1/auth/signup-options"));
        assertFalse(filled.contains("\"positions\":[]") || filled.contains("\"projects\":[]"), filled);
        assertEquals(filled, read(get("/api/v1/auth/signup-options")));
        verify(projectRepository).findAllByOrderByNameAsc();
        verify(positionRepository).findSignupPositions();
    }

    @Test
    void formsStayCachedUntilAFormOrWorkflowChanges() throws Exception {
        String name = "Cached " + UUID.randomUUID();
        String before = read(get("/api/v1/forms"));
        UUID form = jdbc.queryForObject("insert into form(type, name) values ('LEAVE', ?) returning id", UUID.class, name);
        assertEquals(before, read(get("/api/v1/forms")));
        assertTrue(read(get("/api/v1/forms").param("search", name)).contains(name));

        call(director, "MANAGER", put("/api/v1/workflows/{id}", form).content("""
                {"workflowId":null,"name":"Flow","rules":[{"stepType":"LEVEL","approvalLevel":1}]}
                """)).andExpect(status().isOk());
        assertTrue(read(get("/api/v1/forms")).contains(name));

        call(director, "MANAGER", put("/api/v1/forms/{id}", form).content("""
                {"type":"LEAVE","name":"%s renamed"}
                """.formatted(name))).andExpect(status().isOk());
        assertTrue(read(get("/api/v1/forms")).contains(name + " renamed"));

        call(director, "MANAGER", delete("/api/v1/forms/{id}", form)).andExpect(status().isNoContent());
        assertFalse(read(get("/api/v1/forms")).contains(name));
    }

    @Test
    void projectsKeepTheirShiftsInTheCacheUntilOneIsAdded() throws Exception {
        String before = read(get("/api/v1/projects/options"));
        assertTrue(before.contains("startTime"));
        assertEquals(before, read(get("/api/v1/projects/options")));

        String name = "Cached " + UUID.randomUUID();
        call(director, "MANAGER", post("/api/v1/projects").content("""
                {"name":"%s","location":"Office","startDate":"2026-01-01","shifts":[{"name":"Day","startTime":"08:00","endTime":"17:00",
                 "breakStartTime":"12:00","breakEndTime":"13:00","workingDays":[1,2]}]}
                """.formatted(name))).andExpect(status().isCreated());
        assertTrue(read(get("/api/v1/projects/options")).contains(name));
    }

    @Test
    void signupManagersFollowProfileAndAccountChanges() throws Exception {
        String url = "/api/v1/auth/signup-options";
        String name = "Cached " + UUID.randomUUID();
        assertEquals(read(get(url)), read(get(url)));

        userService.updateProfile(director, new UpdateProfileRequest(name, null, null, null));
        assertTrue(read(get(url)).contains(name));

        UUID idleManager = UUID.randomUUID();
        copyUser(director, idleManager, "MANAGER");
        clearCaches();
        assertTrue(read(get(url)).contains(idleManager.toString()));
        callAsAdmin(patch("/api/v1/admin/users/{id}/lock", idleManager)).andExpect(status().is2xxSuccessful());
        assertFalse(read(get(url)).contains(idleManager.toString()));
    }

    @Test
    void settingsAreReadAgainAfterAnUpdate() throws Exception {
        String url = "/api/v1/attendance/settings";
        String before = read(get(url));
        jdbc.update("update attendance_settings set office_radius_meters = 77");
        assertEquals(before, read(get(url)));
        callAsAdmin(put("/api/v1/admin/attendance-settings").content("""
                {"officeRadiusMeters":88,"graceWindowMinutes":10,"punchWindowMinutes":20}
                """)).andExpect(status().isOk());
        assertTrue(read(get(url)).contains("88"));
    }

    @Test
    void checksPermissionsBeforeTheCacheAndEvictsAfterTheCommit() throws Exception {
        read(get("/api/v1/forms"));
        TestSecurityContextHolder.clearContext();
        assertThrows(AuthenticationException.class, () -> formService.list(""));

        var advice = Arrays.stream(((Advised) formService).getAdvisors()).map(advisor -> advisor.getAdvice().getClass()).toList();
        int cache = advice.indexOf(CacheInterceptor.class);
        assertTrue(cache >= 0 && cache < advice.indexOf(TransactionInterceptor.class), advice.toString());
    }
}
