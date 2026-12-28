package me.giangnguyen.attendancetracker.request.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class RequestScheduleConflictException extends ApplicationException {
    public RequestScheduleConflictException() {
        super(HttpStatus.CONFLICT, "REQUEST_SCHEDULE_CONFLICT", "The request overlaps an existing request");
    }
}
