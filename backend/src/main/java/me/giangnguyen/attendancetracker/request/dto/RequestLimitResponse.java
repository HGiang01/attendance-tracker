package me.giangnguyen.attendancetracker.request.dto;

import me.giangnguyen.attendancetracker.form.dto.FormPolicyResponse;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RequestLimitResponse(
        FormPolicyResponse policy,
        LocalDate periodStart,
        BigDecimal used,
        BigDecimal requested,
        boolean exceeded
) {}
