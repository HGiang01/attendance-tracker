package me.giangnguyen.attendancetracker.auth.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class InvalidResetCodeException extends ApplicationException {
    public InvalidResetCodeException() {
        super(HttpStatus.BAD_REQUEST, "INVALID_RESET_CODE", "The code is wrong or has expired");
    }
}
