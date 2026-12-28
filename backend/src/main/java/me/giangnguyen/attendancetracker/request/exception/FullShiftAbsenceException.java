package me.giangnguyen.attendancetracker.request.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class FullShiftAbsenceException extends ApplicationException {
    public FullShiftAbsenceException() {
        super(HttpStatus.BAD_REQUEST, "FULL_SHIFT_ABSENCE", "A late or early request cannot cover the whole shift");
    }
}
