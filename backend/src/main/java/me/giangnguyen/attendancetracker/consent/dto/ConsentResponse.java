package me.giangnguyen.attendancetracker.consent.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

import me.giangnguyen.attendancetracker.consent.type.ConsentPurpose;

// active is true only for an agreement to the current version that has not been withdrawn.
public record ConsentResponse(
        UUID id,
        ConsentPurpose purpose,
        Integer version,
        OffsetDateTime grantedAt,
        OffsetDateTime withdrawnAt,
        boolean active
) {
}
