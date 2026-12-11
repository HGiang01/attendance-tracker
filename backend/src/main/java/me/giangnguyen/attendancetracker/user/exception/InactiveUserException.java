package me.giangnguyen.attendancetracker.user.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class InactiveUserException extends ApplicationException {
    public InactiveUserException() {
        super(HttpStatus.FORBIDDEN, "USER_INACTIVE", "User is inactive");
    }
}
