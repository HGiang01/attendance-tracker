package me.giangnguyen.attendancetracker.attendance.setting;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "attendance_settings")
public class AttendanceSettings {
    @Id
    @Column(name = "id", nullable = false)
    private Short id;

    @Column(name = "office_radius_meters", nullable = false)
    private Integer officeRadiusMeters;

    @Column(name = "grace_window_minutes", nullable = false)
    private Short graceWindowMinutes;

    @Column(name = "punch_window_minutes", nullable = false)
    private Short punchWindowMinutes;
}
