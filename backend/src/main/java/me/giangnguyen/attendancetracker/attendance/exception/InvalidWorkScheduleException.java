package me.giangnguyen.attendancetracker.attendance.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class InvalidWorkScheduleException extends ApplicationException {
    public InvalidWorkScheduleException() {
        super(HttpStatus.CONFLICT, "INVALID_WORK_SCHEDULE", "This schedule does not allow check-in");
    }
}
