package me.giangnguyen.attendancetracker.form.policy;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import me.giangnguyen.attendancetracker.form.Form;
import me.giangnguyen.attendancetracker.form.type.LimitPeriod;
import me.giangnguyen.attendancetracker.form.type.LimitUnit;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@Entity
@Table(name = "form_policy")
public class FormPolicy {
    @Id
    @Column(name = "form_id")
    private UUID formId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "form_id")
    private Form form;

    private String description;

    @Column(name = "limit_value", precision = 10, scale = 2)
    private BigDecimal limitValue;

    @Enumerated(EnumType.STRING)
    @Column(name = "limit_unit", length = 30)
    private LimitUnit limitUnit;

    @Enumerated(EnumType.STRING)
    @Column(name = "limit_period", length = 30)
    private LimitPeriod limitPeriod;

    @Column(name = "legal_basis")
    private String legalBasis;

    @Column(name = "created_at", insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", insertable = false)
    private OffsetDateTime updatedAt;
}
