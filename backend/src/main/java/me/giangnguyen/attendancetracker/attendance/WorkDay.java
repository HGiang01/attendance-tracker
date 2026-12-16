package me.giangnguyen.attendancetracker.attendance;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

import org.hibernate.annotations.ColumnDefault;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinColumns;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import me.giangnguyen.attendancetracker.project.ProjectShift;
import me.giangnguyen.attendancetracker.user.User;

@Getter
@Setter
@Entity
@Table(name = "work_days")
public class WorkDay {
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(name = "id", nullable = false)
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @NotNull
    @Column(name = "work_date", nullable = false)
    private LocalDate workDate;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumns({
            @JoinColumn(name = "project_id", referencedColumnName = "project_id", nullable = false),
            @JoinColumn(name = "shift_id", referencedColumnName = "shift_id", nullable = false)
    })
    private ProjectShift projectShift;

    @NotNull
    @Column(name = "work_mode", nullable = false)
    private String workMode;

    public void setProjectShift(ProjectShift projectShift) {
        this.projectShift = projectShift;
        this.workMode = projectShift == null ? null : projectShift.getWorkMode();
    }

    @NotNull
    @ColumnDefault("0")
    @Column(name = "worked_minutes", nullable = false)
    private Short workedMinutes;

    @NotNull
    @ColumnDefault("0")
    @Column(name = "ot_minutes", nullable = false)
    private Short otMinutes;

    @NotNull
    @ColumnDefault("'IN_PROGRESS'")
    @Column(name = "status", nullable = false, length = Integer.MAX_VALUE)
    private String status;

    @NotNull
    @ColumnDefault("now()")
    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @NotNull
    @ColumnDefault("now()")
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;


}