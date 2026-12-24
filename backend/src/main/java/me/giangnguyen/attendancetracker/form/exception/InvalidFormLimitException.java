package me.giangnguyen.attendancetracker.form.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class InvalidFormLimitException extends ApplicationException {
    public InvalidFormLimitException(String code, String message) {
        super(HttpStatus.BAD_REQUEST, code, message);
    }

    public InvalidFormLimitException() {
        super(HttpStatus.BAD_REQUEST, "INVALID_FORM_LIMIT",
                "Provide a value, unit and period for a fixed limit, or select by agreement alone.");
    }
}
