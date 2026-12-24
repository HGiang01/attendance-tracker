package me.giangnguyen.attendancetracker.form.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Positive;
import me.giangnguyen.attendancetracker.form.type.LimitPeriod;
import me.giangnguyen.attendancetracker.form.type.LimitUnit;

import java.math.BigDecimal;

public record FormPolicyRequest(
        String description,
        @Positive @Digits(integer = 8, fraction = 2) BigDecimal limitValue,
        LimitUnit limitUnit,
        LimitPeriod limitPeriod,
        String legalBasis
) {}
