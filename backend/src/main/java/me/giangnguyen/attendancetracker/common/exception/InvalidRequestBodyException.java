package me.giangnguyen.attendancetracker.common.exception;

import org.springframework.http.HttpStatus;

public class InvalidRequestBodyException extends ApplicationException {
    public InvalidRequestBodyException() {
        super(HttpStatus.BAD_REQUEST, "INVALID_REQUEST_BODY", "Request body is missing or invalid");
    }
}
