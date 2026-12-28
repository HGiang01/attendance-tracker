package me.giangnguyen.attendancetracker.notification.dto;

import me.giangnguyen.attendancetracker.form.type.FormType;
import me.giangnguyen.attendancetracker.notification.type.NotificationType;

import java.util.UUID;

public record RequestNotificationResponse(
        NotificationType type,
        UUID requestId,
        FormType formType,
        String requester
) {
}
