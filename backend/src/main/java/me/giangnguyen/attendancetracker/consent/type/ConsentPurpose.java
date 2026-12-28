package me.giangnguyen.attendancetracker.consent.type;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

// Raise the version with consentVersions in the frontend whenever the consent text changes.
@Getter
@RequiredArgsConstructor
public enum ConsentPurpose {
    ACCOUNT(1),
    LOCATION_PHOTO(1);

    private final int currentVersion;
}
