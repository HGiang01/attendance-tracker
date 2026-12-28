package me.giangnguyen.attendancetracker.notification;

import me.giangnguyen.attendancetracker.notification.dto.RequestNotificationResponse;
import me.giangnguyen.attendancetracker.notification.type.SentNotification;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter.SseEventBuilder;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class NotificationService {
    // The client reconnects after this, which checks its access token again.
    private static final long STREAM_TIMEOUT = Duration.ofMinutes(30).toMillis();

    private static final int REPLAY_LIMIT = 500;

    // shortcut: streams and recent notifications live in this instance only, relay through Kafka before running several instances.
    private final Map<SseEmitter, UUID> streams = new ConcurrentHashMap<>();
    private final Queue<SentNotification> recentNotifications = new ConcurrentLinkedQueue<>();
    // Starting at the current time keeps IDs increasing after a restart.
    private final AtomicLong lastId = new AtomicLong(System.currentTimeMillis());

    /**
     * Opens a stream and first sends what this user missed since lastEventId, such as while a phone was asleep.
     * A poll ends right after that, for clients behind a proxy that holds back open responses.
     */
    public SseEmitter openStream(UUID userId, Long lastEventId, boolean poll) {
        long resumeAfter = lastEventId == null ? lastId.get() : lastEventId;
        SseEmitter stream = new SseEmitter(STREAM_TIMEOUT);
        stream.onTimeout(stream::complete);
        stream.onCompletion(() -> streams.remove(stream));
        if (!poll) {
            streams.put(stream, userId);
        }

        // Response headers are only sent with the first event. Its ID tells the client where to resume.
        List<SseEventBuilder> events = new ArrayList<>();
        events.add(SseEmitter.event().id(String.valueOf(resumeAfter)).comment("connected"));
        recentNotifications.stream()
                .filter(sent -> sent.userId().equals(userId) && sent.id() > resumeAfter)
                .forEach(sent -> events.add(toEvent(sent)));
        send(stream, events, poll);
        return stream;
    }

    /** Must be called in a transaction, so a rolled back change is never announced. */
    public void notifyAfterCommit(UUID userId, RequestNotificationResponse notification) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                SentNotification sent = new SentNotification(lastId.incrementAndGet(), userId, notification);
                recentNotifications.add(sent);
                if (recentNotifications.size() > REPLAY_LIMIT) {
                    recentNotifications.poll();
                }
                streams.forEach((stream, owner) -> {
                    if (owner.equals(userId)) {
                        send(stream, List.of(toEvent(sent)), false);
                    }
                });
            }
        });
    }

    // Keeps idle connections open through proxies and finds closed ones.
    @Scheduled(fixedRate = 25_000)
    public void sendHeartbeats() {
        streams.keySet().forEach(stream -> send(stream, List.of(SseEmitter.event().comment("heartbeat")), false));
    }

    // Open streams would otherwise hold graceful shutdown until its timeout.
    @EventListener(ContextClosedEvent.class)
    public void closeStreams() {
        streams.keySet().forEach(SseEmitter::complete);
    }

    private SseEventBuilder toEvent(SentNotification sent) {
        return SseEmitter.event().id(String.valueOf(sent.id())).data(sent.notification());
    }

    // Writing blocks on a slow client, so it must not hold up a request or the scheduler.
    private void send(SseEmitter stream, List<SseEventBuilder> events, boolean isLast) {
        Thread.startVirtualThread(() -> {
            try {
                for (SseEventBuilder event : events) {
                    stream.send(event);
                }
                if (isLast) {
                    stream.complete();
                }
            } catch (IOException | IllegalStateException e) {
                streams.remove(stream);
            }
        });
    }
}
