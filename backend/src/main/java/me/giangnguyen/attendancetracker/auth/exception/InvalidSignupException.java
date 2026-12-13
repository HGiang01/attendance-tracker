package me.giangnguyen.attendancetracker.auth.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class InvalidSignupException extends ApplicationException {
    public InvalidSignupException() {
        super(HttpStatus.BAD_REQUEST, "INVALID_SIGNUP", "Invalid signup details");
    }
}
