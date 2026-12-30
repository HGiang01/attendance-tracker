package me.giangnguyen.attendancetracker.admin;

import jakarta.persistence.EntityManager;
import me.giangnguyen.attendancetracker.support.AdminTestUsers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AdminPositionTests extends AdminTestUsers {
    private static final String URL = "/api/v1/admin/positions";
    private final String name = "Accountant " + UUID.randomUUID();
    @Autowired EntityManager entityManager;

    private MockHttpServletRequestBuilder create(String name, Object level) {
        return post(URL).content("{\"name\":\"%s\",\"level\":%s}".formatted(name, level));
    }

    private MockHttpServletRequestBuilder rename(UUID id, String name) {
        return put(URL + "/{id}", id).content("{\"name\":\"%s\"}".formatted(name));
    }

    private UUID findPosition(String name) {
        entityManager.flush();
        return jdbc.queryForObject("select id from positions where name = ?", UUID.class, name);
    }

    @Test
    void onlyAdminsManagePositions() throws Exception {
        UUID position = valueOf(UUID.class, "position_id", employee);
        for (var request : List.of(get(URL), create(name, 0), rename(position, name), delete(URL + "/{id}", position))) {
            call(director, "MANAGER", request).andExpect(status().isForbidden());
        }
    }

    @Test
    void createsRenamesAndDeletesWithAnAuditEntryEach() throws Exception {
        callAsAdmin(create("  " + name + " ", 1)).andExpect(status().isCreated());
        UUID id = findPosition(name);
        callAsAdmin(get(URL)).andExpect(jsonPath("$[?(@.id == '%s')].level".formatted(id)).value(1))
                .andExpect(jsonPath("$[?(@.id == '%s')].userCount".formatted(id)).value(0));

        callAsAdmin(rename(id, name + " 2")).andExpect(status().isNoContent());
        // Saving the same name again is not a change.
        callAsAdmin(rename(id, name + " 2")).andExpect(status().isNoContent());
        assertEquals(id, findPosition(name + " 2"));

        callAsAdmin(delete(URL + "/{id}", id)).andExpect(status().isNoContent());
        entityManager.flush();
        assertEquals(0, jdbc.queryForObject("select count(*) from positions where id = ?", Integer.class, id));
        assertEquals(List.of("POSITION_CREATED", "POSITION_DELETED", "POSITION_UPDATED"), jdbc.queryForList(
                "select action from audit_logs where actor_id = ? and target_id = ? order by action", String.class, admin, id));
        callAsAdmin(rename(id, name)).andExpect(status().isNotFound());
    }

    @Test
    void rejectsDuplicateNamesAndInvalidValues() throws Exception {
        callAsAdmin(create(name, 0)).andExpect(status().isCreated());
        callAsAdmin(create(name.toUpperCase(), 1)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("POSITION_ALREADY_EXISTS"));
        callAsAdmin(rename(valueOf(UUID.class, "position_id", employee), name)).andExpect(status().isConflict());
        // Changing only the letter case of its own name is allowed.
        callAsAdmin(rename(findPosition(name), name.toUpperCase())).andExpect(status().isNoContent());
        for (var request : List.of(create(" ", 0), create(name + "x", 3), create(name + "x", -1), create(name + "x", null))) {
            callAsAdmin(request).andExpect(status().isBadRequest());
        }
    }

    @Test
    void keepsPositionsThatAnyAccountStillHas() throws Exception {
        UUID position = valueOf(UUID.class, "position_id", employee);
        jdbc.update("update users set is_active = false, locked_at = now() where id = ?", employee);
        callAsAdmin(delete(URL + "/{id}", position)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("POSITION_IN_USE"));
    }
}
