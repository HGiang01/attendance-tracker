package me.giangnguyen.attendancetracker.admin.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class UserChangeNotAllowedException extends ApplicationException {
    public UserChangeNotAllowedException(String errorCode, String message) {
        super(HttpStatus.CONFLICT, errorCode, message);
    }
}
