package me.giangnguyen.attendancetracker.auth;

import jakarta.mail.Multipart;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import me.giangnguyen.attendancetracker.auth.token.TokenService;
import me.giangnguyen.attendancetracker.common.exception.GlobalExceptionHandler;
import me.giangnguyen.attendancetracker.common.util.ImageStorageUtil;
import me.giangnguyen.attendancetracker.consent.ConsentService;
import me.giangnguyen.attendancetracker.project.ProjectService;
import me.giangnguyen.attendancetracker.support.RequestTestUsers;
import me.giangnguyen.attendancetracker.user.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessagePreparator;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Transactional
class PasswordResetTests extends RequestTestUsers {
    @MockitoBean JavaMailSender javaMailSender;
    @MockitoBean ImageStorageUtil imageStorageUtil;
    @Autowired StringRedisTemplate redis;
    @Autowired TokenService tokenService;
    private final String ip = "test-" + UUID.randomUUID();
    private MockMvc mvc;
    private String email;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        setupUsers();
        email = employee + "@example.test";
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @AfterEach
    void deleteKeys() {
        redis.delete("password-reset:ip:" + ip);
        for (String name : new String[]{"code", "attempts", "delay", "sent"}) {
            redis.delete("password-reset:" + name + ":" + email);
        }
    }

    @Test
    void changesThePasswordOnceAndRevokesTheSession() throws Exception {
        String refreshToken = tokenService.issueRefreshTokenIfNeeded(employee, null);
        sendCode(email.toUpperCase()).andExpect(status().isNoContent());
        String code = receiveCode();

        reset(code, "new secret").andExpect(status().isNoContent())
                .andExpect(cookie().maxAge("refresh_token", 0));
        assertTrue(tokenService.matchesPassword("new secret", jdbc.queryForObject(
                "select password_hash from users where id = ?", String.class, employee)));
        assertTrue(jdbc.queryForObject("select is_revoked from refresh_tokens where refresh_token = ?",
                Boolean.class, tokenService.hashRefreshToken(refreshToken)));
        reset(code, "again").andExpect(status().isBadRequest());
    }

    @Test
    void escapesTheNameAndFillsTheTemplate() throws Exception {
        jdbc.update("update users set full_name = '<b>Ân</b>' where id = ?", employee);
        sendCode(email).andExpect(status().isNoContent());
        String html = receiveHtml();
        assertTrue(html.contains("&lt;b&gt;Ân&lt;/b&gt;"), html);
        assertFalse(html.contains("{{"), html);
    }

    @Test
    void rejectsTheRightCodeAfterFiveWrongAttempts() throws Exception {
        sendCode(email);
        String code = receiveCode();
        String wrongCode = "000000".equals(code) ? "111111" : "000000";
        for (int i = 0; i < 5; i++) {
            reset(wrongCode, "new").andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errorCode").value("INVALID_RESET_CODE"));
        }
        reset(code, "new").andExpect(status().isBadRequest());
        assertEquals("test", jdbc.queryForObject("select password_hash from users where id = ?", String.class, employee));
    }

    @Test
    void aLongPasswordDoesNotUseUpTheCode() throws Exception {
        sendCode(email);
        String code = receiveCode();
        reset(code, "đ".repeat(37)).andExpect(jsonPath("$.errorCode").value("INVALID_PASSWORD"));
        reset(code, "đ".repeat(36)).andExpect(status().isNoContent());
    }

    @Test
    void limitsCodesPerEmail() throws Exception {
        sendCode(email).andExpect(status().isNoContent());
        sendCode(email).andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.errorCode").value("TOO_MANY_RESET_REQUESTS"));
        for (int i = 0; i < 4; i++) {
            redis.delete("password-reset:delay:" + email);
            sendCode(email).andExpect(status().isNoContent());
        }
        redis.delete("password-reset:delay:" + email);
        sendCode(email).andExpect(status().isTooManyRequests());
        assertTrue(redis.getExpire("password-reset:sent:" + email) > 0);
        verify(javaMailSender, after(300).times(5)).send(any(MimeMessagePreparator.class));
    }

    @Test
    void limitsCodesPerIpAddress() throws Exception {
        redis.opsForValue().set("password-reset:ip:" + ip, "30", Duration.ofMinutes(1));
        sendCode(email).andExpect(status().isTooManyRequests());
    }

    @Test
    void answersTheSameForUnknownAndInactiveAccountsWithoutSendingMail() throws Exception {
        jdbc.update("update users set is_active = false where id = ?", employee);
        sendCode(email).andExpect(status().isNoContent());
        reset("000000", "new").andExpect(status().isBadRequest());

        deleteKeys();
        email = UUID.randomUUID() + "@example.test";
        sendCode(email).andExpect(status().isNoContent());
        verify(javaMailSender, after(300).never()).send(any(MimeMessagePreparator.class));
    }

    @Test
    void reportsThatResetIsUnavailableWithoutRedis() throws Exception {
        var brokenRedis = mock(StringRedisTemplate.class, call -> {
            throw new RedisConnectionFailureException("down");
        });
        var service = new AuthService(mock(UserService.class), mock(ProjectService.class), tokenService,
                mock(ConsentService.class), brokenRedis, javaMailSender);
        mvc = MockMvcBuilders.standaloneSetup(new AuthController(service, tokenService))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
        sendCode(email).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.errorCode").value("SERVICE_UNAVAILABLE"));
        reset("123456", "new").andExpect(status().isServiceUnavailable());
        verifyNoInteractions(javaMailSender);
    }

    private String receiveCode() throws Exception {
        String html = receiveHtml();
        var code = Pattern.compile(">([0-9]{6})<").matcher(html);
        assertTrue(code.find(), html);
        return code.group(1);
    }

    private String receiveHtml() throws Exception {
        var captor = ArgumentCaptor.forClass(MimeMessagePreparator.class);
        verify(javaMailSender, timeout(2000)).send(captor.capture());
        var message = new MimeMessage((Session) null);
        captor.getValue().prepare(message);
        message.saveChanges();
        assertEquals(email, message.getAllRecipients()[0].toString());
        var raw = new ByteArrayOutputStream();
        message.writeTo(raw);
        assertTrue(raw.toString(StandardCharsets.UTF_8).contains("Content-ID: <logo>"));

        // mixed > related > alternative > plain text, HTML
        var related = (Multipart) ((Multipart) message.getContent()).getBodyPart(0).getContent();
        var alternative = (Multipart) related.getBodyPart(0).getContent();
        return (String) alternative.getBodyPart(1).getContent();
    }

    private ResultActions sendCode(String address) throws Exception {
        return mvc.perform(post("/api/v1/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\"}".formatted(address))
                .with(request -> {
                    request.setRemoteAddr(ip);
                    return request;
                }));
    }

    private ResultActions reset(String code, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"code\":\"%s\",\"new_password\":\"%s\"}".formatted(email, code, password)));
    }
}
