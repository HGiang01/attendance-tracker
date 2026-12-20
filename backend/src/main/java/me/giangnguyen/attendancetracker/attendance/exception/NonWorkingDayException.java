package me.giangnguyen.attendancetracker.attendance.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class NonWorkingDayException extends ApplicationException {
    public NonWorkingDayException() {
        super(HttpStatus.CONFLICT, "NON_WORKING_DAY", "Today is outside the default shift working days");
    }
}
