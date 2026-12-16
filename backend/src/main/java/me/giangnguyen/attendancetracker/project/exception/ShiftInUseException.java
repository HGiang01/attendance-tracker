package me.giangnguyen.attendancetracker.project.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class ShiftInUseException extends ApplicationException {
    public ShiftInUseException() {
        super(HttpStatus.CONFLICT, "SHIFT_IN_USE", "Cannot change a shift used by recorded work days");
    }
}
