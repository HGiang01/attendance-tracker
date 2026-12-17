package me.giangnguyen.attendancetracker.project.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class ProjectHasAttendanceException extends ApplicationException {
    public ProjectHasAttendanceException() {
        super(HttpStatus.CONFLICT, "PROJECT_HAS_ATTENDANCE", "Only the project end date can be extended after the first check-in");
    }
}
