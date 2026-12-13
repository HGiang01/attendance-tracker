package me.giangnguyen.attendancetracker.auth.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class InsufficientAuthorityException extends ApplicationException {
    public InsufficientAuthorityException() {
        super(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "Insufficient authority for this resource");
    }
}
