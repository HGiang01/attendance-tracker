package me.giangnguyen.attendancetracker.attendance.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class LeaveDayException extends ApplicationException {
    public LeaveDayException() {
        super(HttpStatus.CONFLICT, "LEAVE_DAY", "This day is covered by approved leave");
    }
}
