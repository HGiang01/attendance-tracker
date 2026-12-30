package me.giangnguyen.attendancetracker.user.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class PositionInUseException extends ApplicationException {
    public PositionInUseException() {
        super(HttpStatus.CONFLICT, "POSITION_IN_USE", "Accounts still have this position");
    }
}
