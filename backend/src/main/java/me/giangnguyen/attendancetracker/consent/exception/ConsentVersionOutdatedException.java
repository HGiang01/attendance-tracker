package me.giangnguyen.attendancetracker.consent.exception;

import org.springframework.http.HttpStatus;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;

public class ConsentVersionOutdatedException extends ApplicationException {
    public ConsentVersionOutdatedException() {
        super(HttpStatus.CONFLICT, "CONSENT_VERSION_OUTDATED", "The consent text has changed. Reload the page.");
    }
}
