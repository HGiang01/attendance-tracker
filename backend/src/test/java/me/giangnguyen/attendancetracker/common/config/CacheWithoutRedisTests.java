package me.giangnguyen.attendancetracker.common.config;

import me.giangnguyen.attendancetracker.support.AdminTestUsers;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Nothing listens on port 1. */
@TestPropertySource(properties = {"spring.cache.type=redis", "spring.data.redis.port=1"})
class CacheWithoutRedisTests extends AdminTestUsers {
    @Test
    void readsAndSavesInTheDatabase() throws Exception {
        for (String url : new String[]{"/api/v1/forms", "/api/v1/projects/options", "/api/v1/auth/signup-options"}) {
            call(employee, "EMPLOYEE", get(url)).andExpect(status().isOk());
        }
        callAsAdmin(put("/api/v1/admin/attendance-settings").content("""
                {"officeRadiusMeters":88,"graceWindowMinutes":10,"punchWindowMinutes":20}
                """)).andExpect(status().isOk());
        call(employee, "EMPLOYEE", get("/api/v1/attendance/settings")).andExpect(status().isOk())
                .andExpect(jsonPath("$.officeRadiusMeters").value(88));
    }
}
