package me.giangnguyen.attendancetracker.attendance.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class AttendanceDayNotFoundException extends ApplicationException {
    public AttendanceDayNotFoundException() {
        super(HttpStatus.NOT_FOUND, "ATTENDANCE_DAY_NOT_FOUND", "No attendance schedule for this date");
    }
}
