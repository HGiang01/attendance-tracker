package me.giangnguyen.attendancetracker.auth.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class TooManyResetRequestsException extends ApplicationException {
    public TooManyResetRequestsException() {
        super(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_RESET_REQUESTS", "Too many codes requested, try again later");
    }
}
