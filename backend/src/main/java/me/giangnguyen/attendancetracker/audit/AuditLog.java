package me.giangnguyen.attendancetracker.audit;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import me.giangnguyen.attendancetracker.audit.type.AuditAction;

@Getter
@Setter
@Entity
@Immutable
@Table(name = "audit_logs")
public class AuditLog {
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(name = "id", nullable = false)
    private UUID id;

    @NotNull
    @Column(name = "actor_id", nullable = false)
    private UUID actorId;

    @NotNull
    @Column(name = "actor_name", nullable = false)
    private String actorName;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false)
    private AuditAction action;

    @Column(name = "target_id")
    private UUID targetId;

    @NotNull
    @Column(name = "target_name", nullable = false)
    private String targetName;

    @NotNull
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "old_values", nullable = false)
    private Map<String, String> oldValues;

    @NotNull
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "new_values", nullable = false)
    private Map<String, String> newValues;

    @NotNull
    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;
}
