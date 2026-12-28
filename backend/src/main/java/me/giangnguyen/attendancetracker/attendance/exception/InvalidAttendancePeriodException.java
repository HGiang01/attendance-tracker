package me.giangnguyen.attendancetracker.attendance.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class InvalidAttendancePeriodException extends ApplicationException {
    public InvalidAttendancePeriodException() {
        super(HttpStatus.BAD_REQUEST, "INVALID_ATTENDANCE_PERIOD", "Select dates within the requested month");
    }
}
