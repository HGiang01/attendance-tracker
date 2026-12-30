package me.giangnguyen.attendancetracker.admin;

import jakarta.persistence.EntityManager;
import me.giangnguyen.attendancetracker.support.AdminTestUsers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminAttendanceSettingsTests extends AdminTestUsers {
    private static final String UPDATE_URL = "/api/v1/admin/attendance-settings";
    private static final String READ_URL = "/api/v1/attendance/settings";
    @Autowired EntityManager entityManager;

    private MockHttpServletRequestBuilder update(Object radius, Object grace, Object punch) {
        return put(UPDATE_URL).content("""
                {"officeRadiusMeters":%s,"graceWindowMinutes":%s,"punchWindowMinutes":%s}
                """.formatted(radius, grace, punch));
    }

    @Test
    void everyoneReadsAndOnlyAdminsUpdate() throws Exception {
        call(manager, "MANAGER", update(50, 10, 20)).andExpect(status().isForbidden());
        callAsAdmin(update(50, 10, 20)).andExpect(status().isOk());
        entityManager.flush();
        call(employee, "EMPLOYEE", get(READ_URL)).andExpect(status().isOk())
                .andExpect(jsonPath("$.officeRadiusMeters").value(50))
                .andExpect(jsonPath("$.graceWindowMinutes").value(10))
                .andExpect(jsonPath("$.punchWindowMinutes").value(20));

        // Saving the same values again is not a change.
        callAsAdmin(update(50, 10, 20)).andExpect(status().isOk());
        entityManager.flush();
        assertEquals(List.of("50"), jdbc.queryForList("""
                select new_values->>'officeRadiusMeters' from audit_logs
                where actor_id = ? and action = 'SETTINGS_UPDATED'
                """, String.class, admin));
    }

    @Test
    void rejectsValuesOutsideTheLimits() throws Exception {
        for (var request : List.of(update(4, 15, 30), update(1001, 15, 30), update(20, -1, 30), update(20, 121, 30),
                update(20, 15, 0), update(20, 15, 61), update("null", 15, 30))) {
            callAsAdmin(request).andExpect(status().isBadRequest());
        }
    }
}
