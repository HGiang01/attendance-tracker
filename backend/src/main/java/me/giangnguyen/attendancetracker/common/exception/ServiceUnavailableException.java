package me.giangnguyen.attendancetracker.common.exception;

import org.springframework.http.HttpStatus;

public class ServiceUnavailableException extends ApplicationException {
    public ServiceUnavailableException() {
        super(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE", "The service is temporarily unavailable");
    }
}
