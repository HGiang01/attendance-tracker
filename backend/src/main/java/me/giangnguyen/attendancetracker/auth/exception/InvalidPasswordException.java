package me.giangnguyen.attendancetracker.auth.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class InvalidPasswordException extends ApplicationException {
    public InvalidPasswordException() {
        super(HttpStatus.BAD_REQUEST, "INVALID_PASSWORD", "The password is longer than 72 bytes");
    }
}
