package me.giangnguyen.attendancetracker.support;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.UUID;

public abstract class RequestTestUsers {
    @Autowired protected JdbcTemplate jdbc;
    protected final UUID director = UUID.randomUUID();
    protected final UUID manager = UUID.randomUUID();
    protected final UUID employee = UUID.randomUUID();

    protected void setupUsers() {
        UUID project = jdbc.queryForObject("""
                insert into projects(name, location, start_date) values (?, 'Office', '2040-01-01') returning id
                """, UUID.class, "Routing " + employee);
        UUID shift = jdbc.queryForObject("""
                insert into shifts(project_id, name, start_time, end_time, break_start_time, break_end_time)
                values (?, 'Morning', '08:00', '17:00', '12:00', '13:00') returning id
                """, UUID.class, project);
        UUID parent = null;
        int level = 2;
        for (UUID id : List.of(director, manager, employee)) {
            UUID position = jdbc.queryForObject("insert into positions(name, level) values (?, ?) returning id",
                    UUID.class, "Position " + id, level);
            jdbc.update("""
                    insert into users(id, full_name, password_hash, email, citizen_id, position_id, role,
                                      manager_id, default_project_id, default_shift_id, default_work_mode)
                    values (?, 'Test', 'test', ?, ?, ?, ?, ?, ?, ?, 'OFFICE')
                    """, id, id + "@example.test", "%012d".formatted(Math.floorMod(id.getLeastSignificantBits(),
                            1_000_000_000_000L)), position, level == 0 ? "EMPLOYEE" : "MANAGER", parent, project, shift);
            parent = id;
            level--;
        }
    }
}
