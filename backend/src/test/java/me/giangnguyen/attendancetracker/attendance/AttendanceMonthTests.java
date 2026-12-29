package me.giangnguyen.attendancetracker.attendance;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;
import static org.hamcrest.Matchers.equalTo;
import java.util.UUID;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import me.giangnguyen.attendancetracker.auth.token.TokenService;
import me.giangnguyen.attendancetracker.attendance.schedule.WorkScheduleRepository;

@SpringBootTest
@Transactional
class AttendanceMonthTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired TokenService tokens;
    @Autowired WorkScheduleRepository schedules;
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
    void countsOnlyFinalDayStatusesForTheSignedInUserAndMonth() throws Exception {
        String token = "Bearer " + tokens.generateToken(employee, "EMPLOYEE");
        mvc.perform(get(url + "/summary").header("Authorization", token))
                .andExpect(jsonPath("$.completedDays").value(0))
                .andExpect(jsonPath("$.incompleteDays").value(0))
                .andExpect(jsonPath("$.leaveDays").value(0));

        jdbc.update("""
                insert into work_days(user_id, work_date, project_id, shift_id, status)
                select u.id, d.dt, u.default_project_id, u.default_shift_id, d.state
                from users u cross join (values
                    (date '2040-02-01', 'COMPLETED'), (date '2040-02-02', 'INCOMPLETE'),
                    (date '2040-02-03', 'PENDING'), (date '2040-02-04', 'IN_PROGRESS'),
                    (date '2040-02-05', 'LEAVE'), (date '2040-02-29', 'COMPLETED'),
                    (date '2040-03-01', 'LEAVE')
                ) d(dt, state) where u.id in (?, ?)
                """, employee, manager);
        mvc.perform(get(url + "/summary").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completedDays").value(2))
                .andExpect(jsonPath("$.incompleteDays").value(1))
                .andExpect(jsonPath("$.leaveDays").value(1))
                .andExpect(jsonPath("$.days.length()").value(29));
    }

    @Test
    void marksOnlyPastDaysWithMissingPunchesIncomplete() {
        jdbc.update("""
                insert into work_days(user_id, work_date, project_id, shift_id)
                select id, dt, default_project_id, default_shift_id
                from users cross join (values (date '2040-02-01'), (date '2040-02-02')) days(dt)
                where id = ?
                """, employee);
        jdbc.update("""
                insert into work_schedules(work_day_id, work_mode, event_type, scheduled_time)
                select id, 'OFFICE', 'CHECK_OUT', (work_date + time '17:00') at time zone 'Asia/Ho_Chi_Minh'
                from work_days where user_id = ?
                """, employee);
        jdbc.update("update work_days set status = 'IN_PROGRESS' where user_id = ? and work_date = '2040-02-01'", employee);
        schedules.markMissedSchedulesBefore(java.time.LocalDate.of(2040, 2, 2));
        assertEquals(List.of("INCOMPLETE", "PENDING"), jdbc.queryForList(
                "select status from work_days where user_id = ? order by work_date", String.class, employee));
    }

    @Test
    void managerOverviewOmitsZeroHoursButKeepsPartialDaysAndOvertimeOnly() throws Exception {
        String path = "/api/v1/attendance/months/2040-02";
        String token = "Bearer " + tokens.generateToken(manager, "MANAGER");
        jdbc.update("""
                insert into work_days(user_id, work_date, project_id, shift_id, worked_minutes, ot_minutes)
                select id, dt, default_project_id, default_shift_id, minutes, extra
                from users cross join (values (date '2040-02-01', 0, 0),
                    (date '2040-02-02', 120, 0), (date '2040-02-03', 0, 60)) days(dt, minutes, extra)
                where id = ?
                """, employee);
        mvc.perform(get(path).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.users[?(@.id == '" + manager + "')]").isEmpty())
                .andExpect(jsonPath("$.totals[?(@.userId == '" + manager + "')]").isEmpty());
        for (int i = 1; i <= 3; i++) {
            var result = mvc.perform(get(path).header("Authorization", token)
                    .param("dates", "2040-02-0" + i).param("userId", employee.toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.users[?(@.id == '" + employee + "')]").isNotEmpty());
            if (i == 1) {
                result.andExpect(jsonPath("$.totals").isEmpty());
            } else {
                result.andExpect(jsonPath("$.totals[0].workDays").value(0))
                        .andExpect(jsonPath("$.totals[0].overtimeHours").value(i == 3 ? 1.0 : 0.0));
            }
        }
    }

    @Test
    void exportsOneMarkPerDayForEveryEmployee() throws Exception {
        String path = "/api/v1/attendance/months/2024-02/export";
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(get(path).header("Authorization", "Bearer " + tokens.generateToken(employee, "EMPLOYEE")))
                .andExpect(status().isForbidden());

        jdbc.update("update users set full_name = ? where id = ?",
                "Export " + employee, employee);
        jdbc.update("""
                insert into work_days(user_id, work_date, project_id, shift_id, status, worked_minutes, ot_minutes)
                select id, dt, default_project_id, default_shift_id, state, minutes, extra
                from users cross join (values (date '2024-02-05', 'COMPLETED', 480, 180),
                    (date '2024-02-06', 'COMPLETED', 480, 0), (date '2024-02-07', 'COMPLETED', 465, 0),
                    (date '2024-02-08', 'LEAVE', 480, 0), (date '2024-02-09', 'LEAVE', 0, 0),
                    (date '2024-02-10', 'INCOMPLETE', 240, 0), (date '2024-02-11', 'PENDING', 0, 90)
                ) days(dt, state, minutes, extra)
                where id = ?
                """, employee);
        jdbc.update("""
                insert into work_schedules(work_day_id, work_mode, event_type, scheduled_time)
                select d.id, m.mode, 'CHECK_IN', (d.work_date + time '08:00') at time zone 'Asia/Ho_Chi_Minh'
                from work_days d join (values (date '2024-02-05', 'OFFICE'), (date '2024-02-06', 'BUSINESS_TRIP'),
                    (date '2024-02-07', 'FIELD'), (date '2024-02-10', 'OFFICE')) m(dt, mode) on m.dt = d.work_date
                where d.user_id = ?
                """, employee);

        byte[] file = mvc.perform(get(path).header("Authorization", "Bearer " + tokens.generateToken(manager, "MANAGER")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(file))) {
            assertEquals(1, workbook.getNumberOfSheets());
            var sheet = workbook.getSheetAt(0);
            Row row = null;
            boolean managerListed = false;
            int signatures = 0;
            for (var candidate : sheet) {
                var name = candidate.getCell(2);
                if (name != null && name.toString().equals("Export " + employee)) row = candidate;
                if (name != null && name.toString().equals("Test")) managerListed = true;
                var signature = candidate.getCell(3);
                if (signature != null && signature.toString().equals("Người lập")) signatures++;
            }
            assertNotNull(row);
            assertTrue(managerListed);
            assertEquals(1, signatures);
            var marks = new ArrayList<String>();
            for (int day = 1; day <= 13; day++) marks.add(row.getCell(3 + day).getStringCellValue());
            assertEquals(List.of("", "", "", "", "V+3H", "C", "N", "HL", "KL", "", "1.5H", "", ""), marks);
            assertEquals("", row.getCell(41).toString());
            assertEquals("Chủ Nhật", sheet.getRow(7).getCell(7).getStringCellValue());
            assertFalse(sheet.isColumnHidden(32));
            assertTrue(sheet.isColumnHidden(33));
        }
    }

    @Test
    void paidLeaveCountsAsAWorkdayAndUnpaidLeaveDoesNot() throws Exception {
        jdbc.update("""
                insert into work_days(user_id, work_date, project_id, shift_id, status, worked_minutes, ot_minutes)
                select id, dt, default_project_id, default_shift_id, state, minutes, extra
                from users cross join (values (date '2040-02-01', 'LEAVE', 480, 120), (date '2040-02-02', 'LEAVE', 0, 0),
                    (date '2040-02-04', 'COMPLETED', 0, 60)) days(dt, state, minutes, extra)
                where id = ?
                """, employee);
        jdbc.update("insert into work_days(user_id, work_date, project_id, shift_id, status) "
                + "select id, '2040-02-02', default_project_id, default_shift_id, 'LEAVE' from users where id = ?", manager);
        String worker = "$.totals[?(@.userId == '" + employee + "')]";
        mvc.perform(get("/api/v1/attendance/months/2040-02")
                        .header("Authorization", "Bearer " + tokens.generateToken(manager, "MANAGER")))
                .andExpect(jsonPath(worker + ".workDays").value(equalTo(List.of(1))))
                .andExpect(jsonPath(worker + ".overtimeHours").value(equalTo(List.of(3.0))))
                .andExpect(jsonPath("$.users[?(@.id == '" + manager + "')]").isEmpty());
        mvc.perform(get(url + "/summary").header("Authorization", "Bearer " + tokens.generateToken(employee, "EMPLOYEE")))
                .andExpect(jsonPath("$.completedDays").value(0))
                .andExpect(jsonPath("$.leaveDays").value(2))
                .andExpect(jsonPath("$.days[0].ranges[0].category").value("overtimeHours"));
    }

    @Test
    void managersCountQualifyingDaysIndependentlyOfOvertime() throws Exception {
        String path = "/api/v1/attendance/months/2040-02";
        String token = "Bearer " + tokens.generateToken(manager, "MANAGER");
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(get(path).header("Authorization", "Bearer " + tokens.generateToken(employee, "EMPLOYEE")))
                .andExpect(status().isForbidden());

        UUID day = jdbc.queryForObject("""
                insert into work_days(user_id, work_date, project_id, shift_id, status)
                select id, '2040-02-02', default_project_id, default_shift_id, 'COMPLETED'
                from users where id = ? returning id
                """, UUID.class, employee);
        punch(day, "OFFICE", "CHECK_IN", "08:00", "08:00");
        punch(day, "OFFICE", "CHECK_OUT", "17:00", "17:00");
        punch(day, "OVERTIME", "CHECK_IN", "17:00", "17:00");
        punch(day, "OVERTIME", "CHECK_OUT", "18:30", "18:30");
        jdbc.update("""
                insert into work_days(user_id, work_date, project_id, shift_id, status, worked_minutes, ot_minutes)
                select id, dt, default_project_id, default_shift_id, 'COMPLETED', minutes, extra
                from users cross join (values
                    (date '2040-02-27', 464, 60),
                    (date '2040-02-28', 465, 0),
                    (date '2040-02-29', 480, 0),
                    (date '2040-03-01', 480, 60)
                ) dates(dt, minutes, extra)
                where id = ?
                """, employee);
        jdbc.update("""
                insert into work_days(user_id, work_date, project_id, shift_id, status, worked_minutes, ot_minutes)
                select id, '2040-02-01', default_project_id, default_shift_id, 'INCOMPLETE', 464, 90
                from users where id = ?
                """, manager);
        String worker = "$.totals[?(@.userId == '" + employee + "')]";
        String supervisor = "$.totals[?(@.userId == '" + manager + "')]";
        mvc.perform(get(path).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.users[?(@.id == '" + employee + "')].fullName").value(equalTo(List.of("Test"))))
                .andExpect(jsonPath(worker + ".workDays").value(equalTo(List.of(2))))
                .andExpect(jsonPath(worker + ".overtimeHours").value(equalTo(List.of(2.5))))
                .andExpect(jsonPath(supervisor + ".overtimeHours").value(equalTo(List.of(1.5))))
                .andExpect(jsonPath(supervisor + ".workDays").value(equalTo(List.of(0))));

        UUID project = jdbc.queryForObject("select default_project_id from users where id = ?", UUID.class, employee);
        mvc.perform(get(path).header("Authorization", token)
                        .param("projectId", project.toString()).param("userId", employee.toString())
                        .param("dates", "2040-02-02", "2040-02-28", "2040-02-28"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totals.length()").value(1))
                .andExpect(jsonPath("$.totals[0].workDays").value(1))
                .andExpect(jsonPath("$.totals[0].overtimeHours").value(1.5))
                .andExpect(jsonPath("$.projects[?(@.id == '" + project + "')].name").value(equalTo(List.of("Monthly " + employee))))
                .andExpect(jsonPath("$.users[?(@.id == '" + manager + "')]").isNotEmpty());
        mvc.perform(get(path).header("Authorization", token).param("userId", employee.toString())
                        .param("from", "2040-02-27").param("to", "2040-02-29"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totals[0].workDays").value(2))
                .andExpect(jsonPath("$.totals[0].overtimeHours").value(1.0));
        mvc.perform(get(path).header("Authorization", token).param("dates", "2040-02-02")
                        .param("projectId", UUID.randomUUID().toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totals").isEmpty());
        mvc.perform(get(path).header("Authorization", token).param("dates", "2040-03-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_ATTENDANCE_PERIOD"));
        mvc.perform(get(path).header("Authorization", token).param("from", "2040-02-02").param("to", "2040-02-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_ATTENDANCE_PERIOD"));

        jdbc.update("update users set manager_id = null where id = ?", employee);
        jdbc.update("update positions set level = 2 where id = (select position_id from users where id = ?)", manager);
        mvc.perform(get(path).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath(supervisor).isEmpty());
    }

    @Test
    void changingManagerLevelOnlyChangesAttendanceRequirement() {
        assertEquals(true, jdbc.queryForObject("select is_attendance_required from users where id = ?",
                Boolean.class, manager));
        UUID director = jdbc.queryForObject("insert into positions(name, level) values (?, 2) returning id",
                UUID.class, "Director " + manager);
        jdbc.update("update users set manager_id = null where id = ?", employee);
        jdbc.update("update users set position_id = ? where id = ?", director, manager);
        assertEquals(false, jdbc.queryForObject("select is_attendance_required from users where id = ?",
                Boolean.class, manager));
        assertEquals("MANAGER", jdbc.queryForObject("select role from users where id = ?", String.class, manager));
    }

    @ParameterizedTest
    @CsvSource({ "06:45, 4500", "07:00, 3600", "07:15, 2700", "07:30, 1800", "07:45, 900" })
    void splitsRecordedMinutesWithoutCountingLunchOrOvertimeTwice(String entry, int earlySeconds) throws Exception {
        var day = jdbc.queryForObject("""
                insert into work_days(user_id, work_date, project_id, shift_id, status)
                select id, '2040-02-02', default_project_id, default_shift_id, 'COMPLETED'
                from users where id = ? returning id
                """, UUID.class, employee);
        punch(day, "OFFICE", "CHECK_IN", "08:00", entry);
        punch(day, "OFFICE", "CHECK_OUT", "17:00", "18:00", "LATE");
        punch(day, "OVERTIME", "CHECK_IN", "17:30", "17:30");
        punch(day, "OVERTIME", "CHECK_OUT", "18:30", "18:30");
        String summary = url + "/summary";
        mvc.perform(get(summary)).andExpect(status().isUnauthorized());
        mvc.perform(get(summary).header("Authorization", "Bearer " + tokens.generateToken(employee, "EMPLOYEE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days.length()").value(29))
                .andExpect(jsonPath("$.days[0].regularHours").doesNotExist())
                .andExpect(jsonPath("$.days[0].ranges").isEmpty())
                .andExpect(jsonPath("$.days[1].workMode").value("OFFICE"))
                .andExpect(jsonPath("$.days[1].ranges[?(@.category == 'earlyArrivalHours')].durationSeconds")
                        .value(equalTo(List.of(earlySeconds))))
                .andExpect(jsonPath("$.days[1].ranges[?(@.category == 'earlyArrivalHours')].startSecond")
                        .value(equalTo(List.of(28800 - earlySeconds))))
                .andExpect(jsonPath("$.days[1].ranges[?(@.category == 'regularHours')].durationSeconds")
                        .value(equalTo(List.of(14400, 14400))))
                .andExpect(jsonPath("$.days[1].ranges[?(@.category == 'breakHours')].durationSeconds")
                        .value(equalTo(List.of(3600))))
                .andExpect(jsonPath("$.days[1].ranges[?(@.category == 'lateDepartureHours')].durationSeconds")
                        .value(equalTo(List.of(1800))))
                .andExpect(jsonPath("$.days[1].ranges[?(@.category == 'overtimeHours')].durationSeconds")
                        .value(equalTo(List.of(3600))))
                .andExpect(jsonPath("$.days[28].date").value("2040-02-29"));

    }

    @ParameterizedTest
    @CsvSource({ "17:15, 19:10, '5400'", "17:45, 18:15, '1800,3600'" })
    void approvedOvertimeHoursStayTheTotalWhenPunchesDiffer(String entry, String exit, String seconds) throws Exception {
        UUID day = jdbc.queryForObject("""
                insert into work_days(user_id, work_date, project_id, shift_id, ot_minutes)
                select id, '2040-02-02', default_project_id, default_shift_id, 90
                from users where id = ? returning id
                """, UUID.class, employee);
        punch(day, "OVERTIME", "CHECK_IN", "17:30", entry);
        punch(day, "OVERTIME", "CHECK_OUT", "19:00", exit);
        var expected = java.util.Arrays.stream(seconds.split(",")).map(Integer::valueOf).toList();
        mvc.perform(get(url + "/summary").header("Authorization", "Bearer " + tokens.generateToken(employee, "EMPLOYEE")))
                .andExpect(jsonPath("$.days[1].ranges[?(@.category == 'overtimeHours')].durationSeconds")
                        .value(equalTo(expected)));
        mvc.perform(get("/api/v1/attendance/months/2040-02")
                        .header("Authorization", "Bearer " + tokens.generateToken(manager, "MANAGER")))
                .andExpect(jsonPath("$.totals[?(@.userId == '" + employee + "')].overtimeHours").value(equalTo(List.of(1.5))));
    }

    @Test
    void usesFieldLunchPunchesAndDoesNotInferWorkFromAnUnpairedPunch() throws Exception {
        UUID day = jdbc.queryForObject("""
                insert into work_days(user_id, work_date, project_id, shift_id, status)
                select id, '2040-02-02', default_project_id, default_shift_id, 'IN_PROGRESS'
                from users where id = ? returning id
                """, UUID.class, employee);
        punch(day, "FIELD", "CHECK_IN", "08:00", "08:30", "LATE");
        punch(day, "FIELD", "CHECK_OUT", "12:00", "11:45");
        punch(day, "FIELD", "CHECK_IN", "13:00", "13:00");
        String token = "Bearer " + tokens.generateToken(employee, "EMPLOYEE");
        mvc.perform(get(url + "/summary").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days[1].workMode").value("FIELD"))
                .andExpect(jsonPath("$.days[1].ranges[?(@.category == 'regularHours')].durationSeconds")
                        .value(equalTo(List.of(11700))))
                .andExpect(jsonPath("$.days[1].ranges[1].category").value("regularHours"))
                .andExpect(jsonPath("$.days[1].ranges[1].startSecond").value(30600))
                .andExpect(jsonPath("$.days[1].ranges[1].endMinute").doesNotExist())
                .andExpect(jsonPath("$.days[1].ranges[?(@.category == 'earlyDepartureHours')]").isEmpty());

        punch(day, "FIELD", "CHECK_OUT", "17:00", "16:00", "EARLY");
        mvc.perform(get(url + "/summary").header("Authorization", token))
                .andExpect(jsonPath("$.days[1].ranges[?(@.category == 'lateArrivalHours')].durationSeconds")
                        .value(equalTo(List.of(1800))))
                .andExpect(jsonPath("$.days[1].ranges[?(@.category == 'breakHours')].durationSeconds")
                        .value(equalTo(List.of(4500))))
                .andExpect(jsonPath("$.days[1].ranges[?(@.category == 'regularHours')].durationSeconds")
                        .value(equalTo(List.of(11700, 10800))))
                .andExpect(jsonPath("$.days[1].ranges[?(@.category == 'earlyDepartureHours')].durationSeconds")
                        .value(equalTo(List.of(3600))));
        mvc.perform(get(url + "/summary").header("Authorization", "Bearer " + tokens.generateToken(manager, "MANAGER")))
                .andExpect(jsonPath("$.days[1].ranges[?(@.category == 'regularHours')]").isEmpty());
    }

    @Test
    void preservesSecondsAndReturnsUnlocatedTotalsOnlyWithoutPunches() throws Exception {
        UUID day = jdbc.queryForObject("""
                insert into work_days(user_id, work_date, project_id, shift_id, status, worked_minutes)
                select id, '2040-02-02', default_project_id, default_shift_id, 'COMPLETED', 59
                from users where id = ? returning id
                """, UUID.class, employee);
        String token = "Bearer " + tokens.generateToken(employee, "EMPLOYEE");
        mvc.perform(get(url + "/summary").header("Authorization", token))
                .andExpect(jsonPath("$.days[1].ranges[0].startSecond").doesNotExist())
                .andExpect(jsonPath("$.days[1].ranges[0].durationSeconds").value(3540));

        punch(day, "OFFICE", "CHECK_IN", "08:00", "08:00:50", "LATE");
        punch(day, "OFFICE", "CHECK_OUT", "09:00", "09:00:10");
        mvc.perform(get(url + "/summary").header("Authorization", token))
                .andExpect(jsonPath("$.days[1].ranges.length()").value(3))
                .andExpect(jsonPath("$.days[1].ranges[1].startSecond").value(28850))
                .andExpect(jsonPath("$.days[1].ranges[1].durationSeconds").value(3550))
                .andExpect(jsonPath("$.days[1].ranges[2].durationSeconds").value(10));
    }

    @ParameterizedTest
    @CsvSource({"17:15, 0", "17:25, 600", "17:45, 1800"})
    void reportsDedicatedCheckoutWithoutAddingItToWork(String departure, int seconds) throws Exception {
        UUID day = jdbc.queryForObject("""
                insert into work_days(user_id, work_date, project_id, shift_id, status)
                select id, '2040-02-02', default_project_id, default_shift_id, 'COMPLETED'
                from users where id = ? returning id
                """, UUID.class, employee);
        punch(day, "OFFICE", "CHECK_IN", "08:15", "07:47", "EARLY");
        punch(day, "OFFICE", "CHECK_OUT", "17:15", departure, "DEDICATED");
        mvc.perform(get(url + "/summary").header("Authorization", "Bearer " + tokens.generateToken(employee, "EMPLOYEE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days[1].checkInStatus").value("EARLY"))
                .andExpect(jsonPath("$.days[1].checkOutStatus").value("DEDICATED"))
                .andExpect(jsonPath("$.days[1].ranges[?(@.category == 'earlyArrivalHours')].durationSeconds")
                        .value(equalTo(List.of(1680))))
                .andExpect(jsonPath("$.days[1].ranges[?(@.category == 'regularHours')].durationSeconds")
                        .value(equalTo(List.of(13500, 15300))))
                .andExpect(jsonPath("$.days[1].ranges[?(@.category == 'dedicatedHours')].durationSeconds")
                        .value(equalTo(List.of(seconds))))
                .andExpect(jsonPath("$.days[1].ranges[?(@.category == 'dedicatedHours')].startSecond")
                        .value(equalTo(List.of(62100))))
                .andExpect(jsonPath("$.days[1].ranges[?(@.category == 'lateDepartureHours')]").isEmpty());
    }

    private void punch(UUID day, String mode, String type, String planned, String actual) {
        punch(day, mode, type, planned, actual, type.equals("CHECK_IN") ? "EARLY" : "DEDICATED");
    }

    private void punch(UUID day, String mode, String type, String planned, String actual, String grade) {
        jdbc.update("""
                with slot as (
                    insert into work_schedules(work_day_id, work_mode, event_type, scheduled_time, status)
                    values (?, ?, ?, cast(? as timestamptz), ?) returning id
                )
                insert into attendance_events(work_schedule_id, event_time, latitude, longitude)
                select id, cast(? as timestamptz), 10, 106 from slot
                """, day, mode, type, "2040-02-02 " + planned + "+07",
                grade, "2040-02-02 " + actual + "+07");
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
                       (?, 'OVERTIME', 'CHECK_IN', '2040-02-29 07:00+07', 'WAITING'),
                       (?, 'FIELD', 'CHECK_IN', '2040-02-29 08:00+07', 'WAITING'),
                       (?, 'FIELD', 'CHECK_OUT', '2040-02-29 17:00+07', 'WAITING')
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
