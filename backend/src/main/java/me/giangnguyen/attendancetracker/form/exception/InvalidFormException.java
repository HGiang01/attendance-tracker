package me.giangnguyen.attendancetracker.form.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class InvalidFormException extends ApplicationException {
    public InvalidFormException() {
        super(HttpStatus.BAD_REQUEST, "INVALID_FORM", "The selected form does not exist");
    }
}
