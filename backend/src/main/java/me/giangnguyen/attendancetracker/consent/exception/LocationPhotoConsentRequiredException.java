package me.giangnguyen.attendancetracker.consent.exception;

import org.springframework.http.HttpStatus;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;

public class LocationPhotoConsentRequiredException extends ApplicationException {
    public LocationPhotoConsentRequiredException() {
        super(HttpStatus.FORBIDDEN, "LOCATION_PHOTO_CONSENT_REQUIRED",
                "Consent to use location and photos is required to record attendance");
    }
}
