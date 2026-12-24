package me.giangnguyen.attendancetracker.form.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class FormAlreadyExistsException extends ApplicationException {
    public FormAlreadyExistsException() {
        super(HttpStatus.CONFLICT, "FORM_ALREADY_EXISTS", "A form with this name already exists for this type");
    }
}
