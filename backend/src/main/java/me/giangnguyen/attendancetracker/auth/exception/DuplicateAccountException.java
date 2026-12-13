package me.giangnguyen.attendancetracker.auth.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class DuplicateAccountException extends ApplicationException {
    public DuplicateAccountException() {
        super(HttpStatus.CONFLICT, "ACCOUNT_EXISTS", "Email or citizen ID already registered");
    }
}
