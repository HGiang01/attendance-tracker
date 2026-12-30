package me.giangnguyen.attendancetracker.user.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class PositionAlreadyExistsException extends ApplicationException {
    public PositionAlreadyExistsException() {
        super(HttpStatus.CONFLICT, "POSITION_ALREADY_EXISTS", "A position with this name already exists");
    }
}
