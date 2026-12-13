package me.giangnguyen.attendancetracker.auth.exception;

import me.giangnguyen.attendancetracker.common.exception.ApplicationException;
import org.springframework.http.HttpStatus;

public class InvalidJwtSecretException extends ApplicationException {
    public InvalidJwtSecretException() {
        super(HttpStatus.INTERNAL_SERVER_ERROR, "INVALID_JWT_SECRET", "app.security.jwt.secret must contain at least 32 bytes for HS256");
    }
}
