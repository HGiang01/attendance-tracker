package me.giangnguyen.attendancetracker.common.exception;

import org.springframework.http.HttpStatus;

public class DataConflictException extends ApplicationException {
    public DataConflictException() {
        super(HttpStatus.CONFLICT, "DATA_CONFLICT", "Unable to save the supplied data");
    }
}
