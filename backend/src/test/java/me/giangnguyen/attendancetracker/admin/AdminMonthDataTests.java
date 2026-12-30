package me.giangnguyen.attendancetracker.admin;

import jakarta.persistence.EntityManager;
import me.giangnguyen.attendancetracker.support.AdminTestUsers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Uses February 2001, long before the application existed, and rolls back. */
class AdminMonthDataTests extends AdminTestUsers {
    private static final String URL = "/api/v1/admin/month-data/months/{month}";
    @Autowired EntityManager entityManager;

    private UUID insertWorkDay(String date, String photoKey) {
        UUID day = jdbc.queryForObject("""
                insert into work_days(user_id, work_date, project_id, shift_id)
                select id, cast(? as date), default_project_id, default_shift_id from users where id = ? returning id
                """, UUID.class, date, employee);
        for (String type : List.of("CHECK_IN", "CHECK_OUT")) {
            UUID schedule = jdbc.queryForObject("""
                    insert into work_schedules(work_day_id, work_mode, event_type, scheduled_time)
                    values (?, 'FIELD', ?, cast(? as timestamptz)) returning id
                    """, UUID.class, day, type, date + "T08:00+07:00");
            if ("CHECK_IN".equals(type)) {
                jdbc.update("""
                        insert into attendance_events(work_schedule_id, latitude, longitude, photo_url)
                        values (?, 10, 106, ?)
                        """, schedule, photoKey);
            }
        }
        return day;
    }

    private long countById(String table, UUID id) {
        return jdbc.queryForObject("select count(*) from " + table + " where id = ?", Long.class, id);
    }

    @Test
    void deletesOneMonthByWorkDateAndRequestEndDate() throws Exception {
        UUID january = insertWorkDay("2001-01-31", "attendance/january.jpg");
        UUID first = insertWorkDay("2001-02-01", "attendance/first.jpg");
        UUID last = insertWorkDay("2001-02-28", "attendance/last.jpg");
        UUID march = insertWorkDay("2001-03-01", "attendance/march.jpg");
        // Whole-day requests end at midnight after their last day.
        UUID endsInJanuary = insertRequest(employee, manager, "2001-01-31T00:00+07:00", "2001-02-01T00:00+07:00");
        UUID endsInFebruary = insertRequest(employee, manager, "2001-01-30T00:00+07:00", "2001-03-01T00:00+07:00",
                "requests/leave.pdf", "legacy-value");
        UUID endsInMarch = insertRequest(employee, manager, "2001-02-28T00:00+07:00", "2001-03-02T00:00+07:00");

        callAsAdmin(get(URL, "2001-02")).andExpect(status().isOk())
                .andExpect(jsonPath("$.workDays").value(2)).andExpect(jsonPath("$.schedules").value(4))
                .andExpect(jsonPath("$.events").value(2)).andExpect(jsonPath("$.requests").value(1))
                .andExpect(jsonPath("$.pendingRequests").value(1)).andExpect(jsonPath("$.approvals").value(1))
                .andExpect(jsonPath("$.files").value(4));
        callAsAdmin(delete(URL, "2001-02").param("confirmation", "02/2001")).andExpect(status().isOk())
                .andExpect(jsonPath("$.workDays").value(2));
        entityManager.flush();

        for (UUID day : List.of(first, last)) {
            assertEquals(0, countById("work_days", day));
        }
        for (UUID day : List.of(january, march)) {
            assertEquals(1, countById("work_days", day));
        }
        assertEquals(0, countById("requests", endsInFebruary));
        assertEquals(1, countById("requests", endsInJanuary));
        assertEquals(1, countById("requests", endsInMarch));
        assertEquals(List.of("attendance/first.jpg", "attendance/last.jpg", "requests/leave.pdf"), jdbc.queryForList(
                "select object_key from stored_file_deletions where object_key like '%/first.jpg' "
                        + "or object_key like '%/last.jpg' or object_key like '%leave%' or object_key like 'legacy%' "
                        + "order by object_key", String.class));
        assertEquals("2", jdbc.queryForObject("""
                select old_values->>'workDays' from audit_logs
                where actor_id = ? and action = 'MONTH_DATA_DELETED' and target_name = '02/2001'
                """, String.class, admin));
        // This transaction has not committed, so every file must still exist.
        verify(imageStorageUtil, never()).deleteImage(any());
    }

    @Test
    void requiresAnEndedMonthTheTypedMonthAndAnAdmin() throws Exception {
        UUID day = insertWorkDay("2001-02-01", "attendance/first.jpg");
        for (String confirmation : List.of("2/2001", "03/2001", "2001-02", "")) {
            callAsAdmin(delete(URL, "2001-02").param("confirmation", confirmation)).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errorCode").value("MONTH_CONFIRMATION_MISMATCH"));
        }
        YearMonth current = YearMonth.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        String typed = "%02d/%d".formatted(current.getMonthValue(), current.getYear());
        callAsAdmin(delete(URL, current).param("confirmation", typed)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("MONTH_NOT_ENDED"));
        callAsAdmin(get(URL, current)).andExpect(status().isBadRequest());
        call(director, "MANAGER", delete(URL, "2001-02").param("confirmation", "02/2001"))
                .andExpect(status().isForbidden());
        assertEquals(1, countById("work_days", day));
    }
}
