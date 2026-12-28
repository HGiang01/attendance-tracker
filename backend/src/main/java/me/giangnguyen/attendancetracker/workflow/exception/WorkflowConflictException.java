package me.giangnguyen.attendancetracker.workflow.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class WorkflowConflictException extends ApplicationException {
    public WorkflowConflictException() {
        super(HttpStatus.CONFLICT, "WORKFLOW_CONFLICT", "The workflow has changed since it was loaded");
    }
}
