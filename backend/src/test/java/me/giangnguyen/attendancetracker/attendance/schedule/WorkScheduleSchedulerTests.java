package me.giangnguyen.attendancetracker.attendance.schedule;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.LocalDate;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;

class WorkScheduleSchedulerTests {
    private final WorkScheduleRepository repository = mock(WorkScheduleRepository.class);
    private final WorkScheduleScheduler scheduler = new WorkScheduleScheduler(repository);

    @Test
    void catchesUpOnStartup() {
        scheduler.onApplicationReady();
        verify(repository).markMissedSchedulesBefore(LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")));
    }

    @Test
    void excludesTodayAtMidnight() {
        scheduler.atMidnight();
        verify(repository).markMissedSchedulesBefore(LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")));
    }
}
