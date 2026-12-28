package me.giangnguyen.attendancetracker.consent.dto;

import jakarta.validation.constraints.NotNull;
import me.giangnguyen.attendancetracker.consent.type.ConsentPurpose;

public record ConsentRequest(@NotNull ConsentPurpose purpose, @NotNull Integer version) {
}
