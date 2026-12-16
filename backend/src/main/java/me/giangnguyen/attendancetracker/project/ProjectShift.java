package me.giangnguyen.attendancetracker.project;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Getter
@Entity
@Table(name = "project_shifts")
@IdClass(ProjectShiftId.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProjectShift {
    @Id
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @Id
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shift_id", nullable = false)
    private Shift shift;

    @Column(name = "work_mode", nullable = false)
    private String workMode;

    @Column(name = "created_at", insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    public ProjectShift(Project project, Shift shift) {
        this.project = project;
        this.shift = shift;
        this.workMode = shift.getWorkMode();
    }
}
