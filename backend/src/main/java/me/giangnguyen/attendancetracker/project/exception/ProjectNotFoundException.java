package me.giangnguyen.attendancetracker.project.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class ProjectNotFoundException extends ApplicationException {
    public ProjectNotFoundException() {
        super(HttpStatus.NOT_FOUND, "PROJECT_NOT_FOUND", "Project not found");
    }
}
