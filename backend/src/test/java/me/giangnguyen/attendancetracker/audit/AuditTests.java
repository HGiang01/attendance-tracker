package me.giangnguyen.attendancetracker.audit;

import jakarta.persistence.EntityManager;
import me.giangnguyen.attendancetracker.audit.type.AuditAction;
import me.giangnguyen.attendancetracker.support.AdminTestUsers;
import me.giangnguyen.attendancetracker.user.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.http.MediaType;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuditTests extends AdminTestUsers {
    private static final String URL = "/api/v1/admin/audit-logs";
    @Autowired EntityManager entityManager;
    @Autowired AuditService auditService;

    private void log(String targetName) {
        auditService.recordChange(entityManager.find(User.class, admin), AuditAction.PROJECT_UPDATED, null, targetName,
                Map.of("name", "Old", "location", "Same"), Map.of("name", "New", "location", "Same"));
        entityManager.flush();
    }

    private List<String> actionsBy(UUID actor) {
        entityManager.flush();
        return jdbc.queryForList("select action from audit_logs where actor_id = ? order by created_at", String.class, actor);
    }

    @Test
    void filtersByPersonActionAndDate() throws Exception {
        String key = UUID.randomUUID().toString();
        log("Đường Láng " + key);
        callAsAdmin(get(URL).param("search", "duong lang " + key).param("action", "PROJECT_UPDATED"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].oldValues.name").value("Old"))
                .andExpect(jsonPath("$.items[0].newValues.name").value("New"))
                .andExpect(jsonPath("$.items[0].newValues.location").doesNotExist());
        callAsAdmin(get(URL).param("search", key).param("action", "USER_LOCKED"))
                .andExpect(jsonPath("$.total").value(0));
        callAsAdmin(get(URL).param("search", key).param("from", "2001-01-01").param("to", "2001-01-31"))
                .andExpect(jsonPath("$.total").value(0));
        call(director, "MANAGER", get(URL)).andExpect(status().isForbidden());
    }

    @Test
    void databaseRejectsUpdates() {
        log("Target");
        assertThrows(DataAccessException.class, () -> jdbc.update("update audit_logs set target_name = 'x'"));
    }

    @Test
    void databaseRejectsDeletes() {
        log("Target");
        assertThrows(DataAccessException.class, () -> jdbc.update("delete from audit_logs"));
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void refusesToLogOutsideTheTransactionOfTheChange() {
        assertThrows(IllegalTransactionStateException.class, () -> auditService.recordChange(new User(),
                AuditAction.PROJECT_UPDATED, null, "Target", Map.of(), Map.of()));
    }

    @Test
    void logsRequestDecisionsAndDeletions() throws Exception {
        UUID approved = insertRequest(employee, manager, "2040-01-02T00:00+07:00", "2040-01-03T00:00+07:00");
        UUID rejected = insertRequest(employee, manager, "2040-01-04T00:00+07:00", "2040-01-05T00:00+07:00");
        UUID deleted = insertRequest(employee, manager, "2040-01-06T00:00+07:00", "2040-01-07T00:00+07:00");
        call(manager, "MANAGER", patch("/api/v1/requests/{id}/approve", approved)).andExpect(status().is2xxSuccessful());
        call(manager, "MANAGER", patch("/api/v1/requests/{id}/reject", rejected)).andExpect(status().is2xxSuccessful());
        call(employee, "EMPLOYEE", delete("/api/v1/requests/{id}", deleted)).andExpect(status().is2xxSuccessful());

        assertEquals(List.of("REQUEST_APPROVED", "REQUEST_REJECTED"), actionsBy(manager));
        assertEquals(List.of("REQUEST_DELETED"), actionsBy(employee));
    }

    @Test
    void logsFormWorkflowAndProjectChanges() throws Exception {
        String name = "Leave " + UUID.randomUUID();
        call(director, "MANAGER", post("/api/v1/forms").content("""
                {"type":"LEAVE","name":"%s","policy":{"limitValue":3,"limitUnit":"DAY","limitPeriod":"PER_YEAR"}}
                """.formatted(name))).andExpect(status().is2xxSuccessful());
        UUID form = jdbc.queryForObject("select id from form where name = ?", UUID.class, name);
        call(director, "MANAGER", put("/api/v1/forms/{id}", form).content("""
                {"type":"LEAVE","name":"%s","policy":{"limitValue":5,"limitUnit":"DAY","limitPeriod":"PER_YEAR"}}
                """.formatted(name))).andExpect(status().is2xxSuccessful());
        call(director, "MANAGER", put("/api/v1/workflows/{id}", form).content("""
                {"workflowId":null,"name":"Flow","rules":[
                 {"stepType":"DURATION","compareOperator":">","threshold":24,"approvalLevel":2},
                 {"stepType":"LEVEL","approvalLevel":1}]}
                """)).andExpect(status().is2xxSuccessful());

        assertEquals(List.of("FORM_CREATED", "FORM_UPDATED", "WORKFLOW_UPDATED"), actionsBy(director));
        assertEquals("{\"limitValue\": \"3\"}", jdbc.queryForObject(
                "select old_values from audit_logs where target_id = ? and action = 'FORM_UPDATED'", String.class, form));
        assertEquals("DURATION > 24 → 2; LEVEL → 1", jdbc.queryForObject(
                "select new_values->>'rules' from audit_logs where action = 'WORKFLOW_UPDATED' and target_id = ?",
                String.class, form));

        call(manager, "MANAGER", post("/api/v1/projects").contentType(MediaType.APPLICATION_JSON).content("""
                {"name":"%s","location":"Site","startDate":"2040-01-01",
                 "shifts":[{"name":"Day","startTime":"08:00","endTime":"17:00","workingDays":[1,2]}]}
                """.formatted(name))).andExpect(status().is2xxSuccessful());
        entityManager.flush();
        UUID project = jdbc.queryForObject("select id from projects where name = ?", UUID.class, name);
        call(manager, "MANAGER", delete("/api/v1/projects/{id}", project)).andExpect(status().is2xxSuccessful());
        assertEquals(List.of("PROJECT_CREATED", "PROJECT_DELETED"), actionsBy(manager));
    }
}
