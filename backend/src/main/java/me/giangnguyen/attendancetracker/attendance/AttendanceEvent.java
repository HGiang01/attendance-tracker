package me.giangnguyen.attendancetracker.attendance;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import me.giangnguyen.attendancetracker.attendance.schedule.WorkSchedule;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.ColumnDefault;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@Entity
@Table(name = "attendance_events")
public class AttendanceEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(name = "id", nullable = false)
    private UUID id;

    @NotNull
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "work_schedule_id", nullable = false, unique = true)
    private WorkSchedule workSchedule;

    @NotNull
    @ColumnDefault("now()")
    @Column(name = "event_time", nullable = false)
    private OffsetDateTime eventTime;

    @NotNull
    @Column(name = "latitude", nullable = false, precision = 9, scale = 6)
    private BigDecimal latitude;

    @NotNull
    @Column(name = "longitude", nullable = false, precision = 9, scale = 6)
    private BigDecimal longitude;

    @Column(name = "photo_url", length = Integer.MAX_VALUE)
    private String photoUrl;


}
