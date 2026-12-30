package me.giangnguyen.attendancetracker.admin;

import jakarta.persistence.EntityManager;
import me.giangnguyen.attendancetracker.support.AdminTestUsers;
import me.giangnguyen.attendancetracker.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AdminUserTests extends AdminTestUsers {
    private static final String URL = "/api/v1/admin/users";
    private static final String START = "2040-01-02T00:00+07:00";
    private static final String END = "2040-01-03T00:00+07:00";
    @Autowired EntityManager entityManager;
    @Autowired UserRepository userRepository;

    private MockHttpServletRequestBuilder assignment(UUID userId, UUID positionOwner, UUID managerId, String workMode) {
        UUID project = valueOf(UUID.class, "default_project_id", userId);
        UUID shift = valueOf(UUID.class, "default_shift_id", userId);
        return assignment(userId, positionOwner, managerId, project, shift, workMode);
    }

    private MockHttpServletRequestBuilder assignment(UUID userId, UUID positionOwner, UUID managerId, UUID project,
                                                     UUID shift, String workMode) {
        return put(URL + "/{id}/assignment", userId).content("""
                {"positionId":"%s","managerId":%s,"projectId":"%s","shiftId":"%s","workMode":"%s"}
                """.formatted(valueOf(UUID.class, "position_id", positionOwner),
                managerId == null ? null : "\"" + managerId + "\"", project, shift, workMode));
    }

    private long auditCount(String action, UUID target) {
        entityManager.flush();
        return jdbc.queryForObject("select count(*) from audit_logs where actor_id = ? and action = ? and target_id = ?",
                Long.class, admin, action, target);
    }

    private void makePending(UUID userId) {
        jdbc.update("update users set is_active = false where id = ?", userId);
    }

    @Test
    void onlyAdminsManageUsers() throws Exception {
        for (var request : List.of(get(URL), patch(URL + "/{id}/lock", employee), patch(URL + "/{id}/unlock", employee),
                patch(URL + "/{id}/activate", employee), patch(URL + "/{id}/reject", employee),
                assignment(employee, employee, manager, "OFFICE"))) {
            call(director, "MANAGER", request).andExpect(status().isForbidden());
        }
    }

    @Test
    void searchesWithoutAccentsAndCombinesFilters() throws Exception {
        String project = valueOf(UUID.class, "default_project_id", employee).toString();
        String position = valueOf(UUID.class, "position_id", employee).toString();
        callAsAdmin(get(URL).param("search", "tran dinh").param("projectId", project).param("positionId", position)
                .param("status", "ACTIVE")).andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].id").value(employee.toString()))
                .andExpect(jsonPath("$.items[0].manager.id").value(manager.toString()))
                .andExpect(jsonPath("$.items[0].citizenId").doesNotExist())
                .andExpect(jsonPath("$.items[0].passwordHash").doesNotExist());
        callAsAdmin(get(URL).param("projectId", project)).andExpect(jsonPath("$.total").value(4));
        callAsAdmin(get(URL).param("projectId", project).param("page", "1"))
                .andExpect(jsonPath("$.items").isEmpty()).andExpect(jsonPath("$.total").value(4));
        callAsAdmin(get(URL).param("projectId", project).param("search", "%")).andExpect(jsonPath("$.total").value(0));

        makePending(employee);
        callAsAdmin(get(URL).param("projectId", project).param("status", "PENDING"))
                .andExpect(jsonPath("$.items[0].id").value(employee.toString()));
        callAsAdmin(get(URL).param("projectId", project).param("status", "LOCKED"))
                .andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void changesPositionManagerAndDerivedFields() throws Exception {
        callAsAdmin(assignment(employee, employee, manager, "FIELD")).andExpect(status().isNoContent());
        entityManager.flush();
        assertEquals("FIELD_WORKER", valueOf(String.class, "role", employee));

        callAsAdmin(assignment(employee, manager, director, "OFFICE")).andExpect(status().isNoContent());
        entityManager.flush();
        assertEquals("MANAGER", valueOf(String.class, "role", employee));
        assertEquals(1, valueOf(Integer.class, "position_level", employee));
        assertEquals(director, valueOf(UUID.class, "manager_id", employee));

        callAsAdmin(assignment(employee, director, null, "OFFICE")).andExpect(status().isNoContent());
        entityManager.flush();
        assertFalse(valueOf(Boolean.class, "is_attendance_required", employee));
        assertEquals(3, auditCount("USER_ASSIGNMENT_UPDATED", employee));
    }

    @Test
    void rejectsAssignmentsThatBreakTheHierarchy() throws Exception {
        for (var request : List.of(
                assignment(employee, employee, director, "OFFICE"),
                assignment(employee, manager, manager, "OFFICE"),
                assignment(employee, director, director, "OFFICE"),
                assignment(employee, manager, director, "FIELD"),
                // An admin has level 2 but approves nothing, so nobody can report to one.
                assignment(employee, manager, admin, "OFFICE"))) {
            callAsAdmin(request).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errorCode").value("INVALID_ASSIGNMENT"));
        }
        UUID otherProject = jdbc.queryForObject("""
                insert into projects(name, location, start_date) values (?, 'Site', '2040-01-01') returning id
                """, UUID.class, "Other " + employee);
        callAsAdmin(assignment(employee, employee, manager, otherProject,
                valueOf(UUID.class, "default_shift_id", employee), "OFFICE"))
                .andExpect(status().is4xxClientError());
        callAsAdmin(assignment(manager, employee, null, "OFFICE")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("USER_HAS_SUBORDINATES"));
        callAsAdmin(assignment(admin, admin, null, "OFFICE")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("ADMIN_NOT_EDITABLE"));
    }

    @Test
    void approversWithPendingRequestsKeepTheirLevelAndStayActive() throws Exception {
        UUID approver = UUID.randomUUID();
        copyUser(manager, approver, "MANAGER");
        UUID request = insertRequest(employee, approver, START, END);

        callAsAdmin(get(URL).param("search", approver.toString()))
                .andExpect(jsonPath("$.items[0].pendingApprovals").value(1));
        callAsAdmin(patch(URL + "/{id}/lock", approver)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("USER_HAS_PENDING_APPROVALS"));
        callAsAdmin(assignment(approver, employee, manager, "OFFICE")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("USER_HAS_PENDING_APPROVALS"));

        // Another approver rejected it, so nothing is left to decide.
        jdbc.update("update requests set status = 'REJECTED', closed_at = now() where id = ?", request);
        callAsAdmin(patch(URL + "/{id}/lock", approver)).andExpect(status().isNoContent());
    }

    @Test
    void lockingEndsTheSessionAndKeepsTheAccountOutOfSignupReview() throws Exception {
        String refreshToken = tokenService.issueRefreshTokenIfNeeded(employee, null);
        callAsAdmin(patch(URL + "/{id}/lock", employee)).andExpect(status().isNoContent());
        entityManager.flush();
        entityManager.clear();

        assertNotNull(refreshToken);
        assertTrue(jdbc.queryForObject("select is_revoked from refresh_tokens where user_id = ?", Boolean.class, employee));
        call(employee, "EMPLOYEE", get("/api/v1/users/me")).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("USER_LOCKED"));
        call(manager, "MANAGER", get("/api/v1/users/pending")).andExpect(jsonPath("$").isEmpty());
        call(manager, "MANAGER", patch("/api/v1/users/{id}/activate", employee)).andExpect(status().isNotFound());
        callAsAdmin(patch(URL + "/{id}/lock", employee)).andExpect(status().isConflict());

        // The same person cannot sign up again, and rejecting a duplicate signup keeps the locked account.
        String email = valueOf(String.class, "email", employee);
        String citizenId = valueOf(String.class, "citizen_id", employee);
        assertTrue(userRepository.existsActiveAccount(email, "000000000000", "0900000000"));
        userRepository.deleteAllByAccount(email, citizenId);

        callAsAdmin(patch(URL + "/{id}/unlock", employee)).andExpect(status().isNoContent());
        entityManager.flush();
        assertTrue(valueOf(Boolean.class, "is_active", employee));
        assertNull(valueOf(java.sql.Timestamp.class, "locked_at", employee));
        assertEquals(1, auditCount("USER_LOCKED", employee));
        assertEquals(1, auditCount("USER_UNLOCKED", employee));
    }

    @Test
    void alwaysKeepsAnActiveAdmin() throws Exception {
        callAsAdmin(patch(URL + "/{id}/lock", admin)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("CANNOT_LOCK_SELF"));

        UUID other = UUID.randomUUID();
        copyUser(admin, other, "ADMIN");
        callAsAdmin(patch(URL + "/{id}/lock", other)).andExpect(status().isNoContent());
        entityManager.flush();
        // A locked admin's access token stays valid for a while but cannot lock the remaining admin.
        call(other, "ADMIN", patch(URL + "/{id}/lock", admin)).andExpect(status().isForbidden());
        assertTrue(valueOf(Boolean.class, "is_active", admin));
    }

    @Test
    void reviewsOnlySignupsWithoutAManager() throws Exception {
        UUID levelTwo = UUID.randomUUID();
        UUID rejected = UUID.randomUUID();
        copyUser(director, levelTwo, "MANAGER");
        copyUser(director, rejected, "MANAGER");
        List.of(levelTwo, rejected, employee).forEach(this::makePending);

        callAsAdmin(patch(URL + "/{id}/activate", levelTwo)).andExpect(status().isNoContent());
        callAsAdmin(patch(URL + "/{id}/reject", rejected)).andExpect(status().isNoContent());
        callAsAdmin(patch(URL + "/{id}/activate", employee)).andExpect(status().isNotFound());
        entityManager.flush();

        assertTrue(valueOf(Boolean.class, "is_active", levelTwo));
        assertEquals(0, jdbc.queryForObject("select count(*) from users where id = ?", Integer.class, rejected));
        assertEquals(1, auditCount("USER_APPROVED", levelTwo));
        assertEquals(1, auditCount("USER_REJECTED", rejected));
        assertEquals(Map.of("status", "REJECTED").toString(), "{status=" + jdbc.queryForObject(
                "select new_values->>'status' from audit_logs where target_id = ?", String.class, rejected) + "}");
    }
}
