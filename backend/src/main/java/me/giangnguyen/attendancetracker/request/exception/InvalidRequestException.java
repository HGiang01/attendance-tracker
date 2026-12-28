package me.giangnguyen.attendancetracker.request.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class InvalidRequestException extends ApplicationException {
    public InvalidRequestException() {
        super(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "The request details do not match the selected form");
    }
}
