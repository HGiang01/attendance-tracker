package me.giangnguyen.attendancetracker.request.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class OvertimeDuringShiftException extends ApplicationException {
    public OvertimeDuringShiftException() {
        super(HttpStatus.BAD_REQUEST, "OVERTIME_DURING_SHIFT", "Overtime cannot overlap the shift");
    }
}
