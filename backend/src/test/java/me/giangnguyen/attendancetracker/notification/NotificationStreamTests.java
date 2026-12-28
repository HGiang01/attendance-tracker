package me.giangnguyen.attendancetracker.notification;

import me.giangnguyen.attendancetracker.auth.token.TokenService;
import me.giangnguyen.attendancetracker.form.type.FormType;
import me.giangnguyen.attendancetracker.notification.dto.RequestNotificationResponse;
import me.giangnguyen.attendancetracker.notification.type.NotificationType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Uses a real server because MockMvc does not run the security filters on async dispatches.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Timeout(20)
class NotificationStreamTests {
    @Autowired NotificationService notificationService;
    @Autowired TransactionTemplate transactionTemplate;
    @Autowired TokenService tokenService;
    @Value("${local.server.port}") int port;

    private final HttpClient client = HttpClient.newHttpClient();

    @AfterEach
    void closeClient() {
        client.shutdownNow();
    }

    @Test
    void sendsOnlyCommittedNotificationsOfTheSignedInUser() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID committed = UUID.randomUUID();

        HttpResponse<InputStream> response = open(tokenService.generateToken(userId, "EMPLOYEE"));
        assertEquals(200, response.statusCode());
        assertTrue(response.headers().firstValue("Content-Type").orElseThrow().startsWith("text/event-stream"));

        transactionTemplate.executeWithoutResult(status -> {
            notificationService.notifyAfterCommit(userId, approved(UUID.randomUUID()));
            status.setRollbackOnly();
        });
        transactionTemplate.executeWithoutResult(status ->
                notificationService.notifyAfterCommit(UUID.randomUUID(), approved(UUID.randomUUID())));
        transactionTemplate.executeWithoutResult(status ->
                notificationService.notifyAfterCommit(userId, approved(committed)));

        try (var reader = new BufferedReader(new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
            String data = firstData(reader);
            assertTrue(data.contains(committed.toString()), data);
            assertTrue(data.contains("\"type\":\"REQUEST_APPROVED\""), data);
        }
    }

    @Test
    void replaysOnlyWhatTheUserMissedSinceTheLastEvent() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID missed = UUID.randomUUID();
        String token = tokenService.generateToken(userId, "EMPLOYEE");
        transactionTemplate.executeWithoutResult(status ->
                notificationService.notifyAfterCommit(userId, approved(UUID.randomUUID())));
        String lastEventId;
        try (var reader = new BufferedReader(new InputStreamReader(open(token).body(), StandardCharsets.UTF_8))) {
            lastEventId = reader.readLine().substring("id:".length());
        }
        transactionTemplate.executeWithoutResult(status -> {
            notificationService.notifyAfterCommit(UUID.randomUUID(), approved(UUID.randomUUID()));
            notificationService.notifyAfterCommit(userId, approved(missed));
        });

        HttpResponse<InputStream> resumed = open("", token, "Last-Event-ID", lastEventId);
        try (var reader = new BufferedReader(new InputStreamReader(resumed.body(), StandardCharsets.UTF_8))) {
            String data = firstData(reader);
            assertTrue(data.contains(missed.toString()), data);
        }

        // A poll returns the same events and then ends by itself.
        HttpResponse<InputStream> poll = open("?poll=true", token, "Last-Event-ID", lastEventId);
        assertEquals("no", poll.headers().firstValue("X-Accel-Buffering").orElseThrow());
        String body = new String(poll.body().readAllBytes(), StandardCharsets.UTF_8);
        assertTrue(body.contains(missed.toString()), body);
    }

    @Test
    void closesOpenStreamsOnShutdown() throws Exception {
        HttpResponse<InputStream> response = open(tokenService.generateToken(UUID.randomUUID(), "EMPLOYEE"));

        notificationService.closeStreams();

        // Reading to the end only returns once the server has closed the stream.
        response.body().readAllBytes();
    }

    @Test
    void rejectsAnonymousUsers() throws Exception {
        assertEquals(401, open("invalid").statusCode());
    }

    private HttpResponse<InputStream> open(String token) throws Exception {
        return open("", token);
    }

    private HttpResponse<InputStream> open(String query, String token, String... headers) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/notifications/stream" + query))
                .header("Authorization", "Bearer " + token)
                .header("Accept", "application/json, text/event-stream");
        if (headers.length > 0) {
            request.headers(headers);
        }
        return client.send(request.build(), HttpResponse.BodyHandlers.ofInputStream());
    }

    private String firstData(BufferedReader reader) throws IOException {
        String line = reader.readLine();
        while (!line.startsWith("data:")) {
            line = reader.readLine();
        }
        return line;
    }

    private RequestNotificationResponse approved(UUID requestId) {
        return new RequestNotificationResponse(NotificationType.REQUEST_APPROVED, requestId, FormType.LEAVE, "An");
    }
}
