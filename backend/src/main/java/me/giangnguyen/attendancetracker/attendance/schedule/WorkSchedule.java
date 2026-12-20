package me.giangnguyen.attendancetracker.attendance.schedule;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import me.giangnguyen.attendancetracker.attendance.AttendanceEvent;
import me.giangnguyen.attendancetracker.attendance.day.WorkDay;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@Entity
@Table(name = "work_schedules")
public class WorkSchedule {
    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "work_day_id", nullable = false)
    private WorkDay workDay;

    @Column(name = "work_mode", nullable = false)
    private String workMode;

    @Column(name = "event_type", nullable = false)
    private String eventType;

    @Column(name = "scheduled_time", nullable = false)
    private OffsetDateTime scheduledTime;

    @Column(nullable = false)
    private String status = "WAITING";

    @OneToOne(mappedBy = "workSchedule", fetch = FetchType.LAZY)
    private AttendanceEvent event;
}
