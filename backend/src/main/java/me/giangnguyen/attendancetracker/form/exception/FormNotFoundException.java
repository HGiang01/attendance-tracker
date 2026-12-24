package me.giangnguyen.attendancetracker.form.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class FormNotFoundException extends ApplicationException {
    public FormNotFoundException() {
        super(HttpStatus.NOT_FOUND, "FORM_NOT_FOUND", "Form not found");
    }
}
