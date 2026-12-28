package me.giangnguyen.attendancetracker.request.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class PendingRequestNotFoundException extends ApplicationException {
    public PendingRequestNotFoundException() {
        super(HttpStatus.NOT_FOUND, "PENDING_REQUEST_NOT_FOUND", "Pending request not found");
    }
}
