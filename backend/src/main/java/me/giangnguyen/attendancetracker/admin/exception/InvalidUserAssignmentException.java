package me.giangnguyen.attendancetracker.admin.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class InvalidUserAssignmentException extends ApplicationException {
    public InvalidUserAssignmentException() {
        super(HttpStatus.BAD_REQUEST, "INVALID_ASSIGNMENT", "The position, manager and work mode do not match");
    }
}
