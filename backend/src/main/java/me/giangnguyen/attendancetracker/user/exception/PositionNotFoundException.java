package me.giangnguyen.attendancetracker.user.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class PositionNotFoundException extends ApplicationException {
    public PositionNotFoundException() {
        super(HttpStatus.NOT_FOUND, "POSITION_NOT_FOUND", "Position was not found");
    }
}
