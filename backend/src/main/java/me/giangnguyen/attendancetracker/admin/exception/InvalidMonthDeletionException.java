package me.giangnguyen.attendancetracker.admin.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class InvalidMonthDeletionException extends ApplicationException {
    public InvalidMonthDeletionException(String errorCode, String message) {
        super(HttpStatus.BAD_REQUEST, errorCode, message);
    }
}
