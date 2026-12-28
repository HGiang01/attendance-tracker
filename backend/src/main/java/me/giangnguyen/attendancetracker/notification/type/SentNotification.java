package me.giangnguyen.attendancetracker.notification.type;

import me.giangnguyen.attendancetracker.notification.dto.RequestNotificationResponse;

import java.util.UUID;

public record SentNotification(long id, UUID userId, RequestNotificationResponse notification) {
}
