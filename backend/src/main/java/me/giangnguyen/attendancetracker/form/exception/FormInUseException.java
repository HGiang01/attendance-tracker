package me.giangnguyen.attendancetracker.form.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class FormInUseException extends ApplicationException {
    public FormInUseException() {
        super(HttpStatus.CONFLICT, "FORM_IN_USE", "This form is in use");
    }
}
