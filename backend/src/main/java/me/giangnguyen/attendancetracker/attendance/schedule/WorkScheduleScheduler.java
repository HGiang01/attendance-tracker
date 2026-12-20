package me.giangnguyen.attendancetracker.attendance.schedule;

import java.time.LocalDate;
import java.time.ZoneId;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class WorkScheduleScheduler {
    private static final String ZONE = "Asia/Ho_Chi_Minh";
    private final WorkScheduleRepository workScheduleRepository;

    // Catch up on startup if the application was offline at midnight.
    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        markMissedSchedules();
    }

    @Scheduled(cron = "0 0 0 * * *", zone = ZONE)
    public void atMidnight() {
        markMissedSchedules();
    }

    private void markMissedSchedules() {
        workScheduleRepository.markMissedSchedulesBefore(LocalDate.now(ZoneId.of(ZONE)));
    }
}
