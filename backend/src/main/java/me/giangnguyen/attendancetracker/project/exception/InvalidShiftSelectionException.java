package me.giangnguyen.attendancetracker.project.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class InvalidShiftSelectionException extends ApplicationException {
    public InvalidShiftSelectionException() {
        super(HttpStatus.BAD_REQUEST, "INVALID_SHIFT_SELECTION", "Shift names must be unique and shift IDs must belong to this project");
    }
}
