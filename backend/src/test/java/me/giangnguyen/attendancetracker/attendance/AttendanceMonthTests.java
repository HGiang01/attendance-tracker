package me.giangnguyen.attendancetracker.attendance;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import me.giangnguyen.attendancetracker.auth.token.TokenService;

@SpringBootTest
@Transactional
class AttendanceMonthTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired TokenService tokens;
    private MockMvc mvc;
    private final UUID manager = UUID.randomUUID();
    private final UUID employee = UUID.randomUUID();
    private final String url = "/api/v1/attendance/me/months/2040-02";

    @BeforeEach
    void setUp(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        UUID project = jdbc.queryForObject("""
                insert into projects(name, location, start_date) values (?, 'Office', '2040-02-01') returning id
                """, UUID.class, "Monthly " + employee);
        UUID shift = jdbc.queryForObject("""
                insert into shifts(project_id, name, start_time, end_time, break_start_time, break_end_time)
                values (?, 'Morning', '08:00', '17:00', '12:00', '13:00') returning id
                """, UUID.class, project);
        for (var id : new UUID[]{manager, employee}) {
            boolean supervisor = manager.equals(id);
            UUID position = jdbc.queryForObject("insert into positions(name, level) values (?, ?) returning id",
                    UUID.class, "Position " + id, supervisor ? 1 : 0);
            jdbc.update("""
                    insert into users(id, full_name, password_hash, email, citizen_id, position_id, role,
                                      manager_id, default_project_id, default_shift_id, default_work_mode)
                    values (?, 'Test', 'test', ?, ?, ?, ?, ?, ?, ?, 'OFFICE')
                    """, id, id + "@example.test", "%012d".formatted(Math.floorMod(id.getLeastSignificantBits(),
                            1_000_000_000_000L)), position, supervisor ? "MANAGER" : "EMPLOYEE",
                    supervisor ? null : manager, project, shift);
        }
    }

    @Test
    void returnsOnlyPersonalDailySummaries() throws Exception {
        String token = "Bearer " + tokens.generateToken(employee, "EMPLOYEE");
        mvc.perform(get(url).header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.days").isEmpty());
        jdbc.update("""
                insert into work_days(user_id, work_date, project_id, shift_id, status)
                select id, '2040-02-01', default_project_id, default_shift_id, 'LEAVE'
                from users where id in (?, ?)
                """, employee, manager);
        UUID day = jdbc.queryForObject("""
                insert into work_days(user_id, work_date, project_id, shift_id, status, worked_minutes)
                select id, '2040-02-29', default_project_id, default_shift_id, 'COMPLETED', 450
                from users where id = ? returning id
                """, UUID.class, employee);
        jdbc.update("""
                insert into work_schedules(work_day_id, work_mode, event_type, scheduled_time, status)
                values (?, 'OFFICE', 'CHECK_IN', '2040-02-29 06:00+07', 'CANCELLED'),
                       (?, 'OVERTIME', 'CHECK_IN', '2040-02-29 07:00+07', 'ON_TIME'),
                       (?, 'FIELD', 'CHECK_IN', '2040-02-29 08:00+07', 'ON_TIME'),
                       (?, 'FIELD', 'CHECK_OUT', '2040-02-29 17:00+07', 'ON_TIME')
                """, day, day, day, day);
        mvc.perform(get(url).param("userId", manager.toString()).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days.length()").value(2))
                .andExpect(jsonPath("$.days[0].status").value("LEAVE"))
                .andExpect(jsonPath("$.days[0].workMode").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.days[1].date").value("2040-02-29"))
                .andExpect(jsonPath("$.days[1].status").value("COMPLETED"))
                .andExpect(jsonPath("$.days[1].workedHours").value(7.5))
                .andExpect(jsonPath("$.days[1].workMode").value("FIELD"))
                .andExpect(jsonPath("$.days[1].length()").value(4));
    }

    @Test
    void personalMonthRequiresLogin() throws Exception {
        mvc.perform(get(url)).andExpect(status().isUnauthorized());
    }

    @Test
    void noEmployeeLookupOrMonthlyWrites() throws Exception {
        String token = "Bearer " + tokens.generateToken(manager, "MANAGER");
        mvc.perform(get("/api/v1/attendance/users/{id}/months/2040-02", employee).header("Authorization", token))
                .andExpect(status().isNotFound());
        mvc.perform(put(url).header("Authorization", token)).andExpect(status().isMethodNotAllowed());
    }
}
