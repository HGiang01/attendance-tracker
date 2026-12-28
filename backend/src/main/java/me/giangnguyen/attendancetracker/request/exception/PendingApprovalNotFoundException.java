package me.giangnguyen.attendancetracker.request.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class PendingApprovalNotFoundException extends ApplicationException {
    public PendingApprovalNotFoundException() {
        super(HttpStatus.NOT_FOUND, "PENDING_APPROVAL_NOT_FOUND", "Pending approval not found");
    }
}
