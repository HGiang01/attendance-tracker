package me.giangnguyen.attendancetracker.workflow.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class NoMatchingWorkflowRuleException extends ApplicationException {
    public NoMatchingWorkflowRuleException() {
        super(HttpStatus.UNPROCESSABLE_CONTENT, "NO_MATCHING_WORKFLOW_RULE", "No workflow rule matches this request");
    }
}
