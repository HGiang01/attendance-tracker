package me.giangnguyen.attendancetracker.user.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class LockedUserException extends ApplicationException {
    public LockedUserException() {
        super(HttpStatus.FORBIDDEN, "USER_LOCKED", "User is locked");
    }
}
