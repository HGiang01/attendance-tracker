package me.giangnguyen.attendancetracker.common.exception;

import org.springframework.http.HttpStatus;

public class InvalidImageException extends ApplicationException {
    public InvalidImageException(String message) {
        super(HttpStatus.BAD_REQUEST, "INVALID_IMAGE", message);
    }
}
