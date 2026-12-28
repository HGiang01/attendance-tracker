package me.giangnguyen.attendancetracker.request.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class InvalidApproverException extends ApplicationException {
    public InvalidApproverException() {
        super(HttpStatus.BAD_REQUEST, "INVALID_APPROVER", "The selected approver cannot review this request");
    }
}
