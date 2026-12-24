package me.giangnguyen.attendancetracker.form.dto;

import me.giangnguyen.attendancetracker.form.type.LimitPeriod;
import me.giangnguyen.attendancetracker.form.type.LimitUnit;

import java.math.BigDecimal;

public record FormPolicyResponse(
        String description,
        BigDecimal limitValue,
        LimitUnit limitUnit,
        LimitPeriod limitPeriod,
        String legalBasis
) {}
