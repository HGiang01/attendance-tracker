package me.giangnguyen.attendancetracker.workflow.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class InvalidWorkflowException extends ApplicationException {
    public InvalidWorkflowException() {
        super(HttpStatus.BAD_REQUEST, "INVALID_WORKFLOW", "The workflow rules are missing or invalid");
    }
}
