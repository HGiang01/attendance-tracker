package me.giangnguyen.attendancetracker.common.config;

import jakarta.servlet.DispatcherType;
import org.springframework.http.ResponseEntity;

import me.giangnguyen.attendancetracker.auth.token.TokenService;
import me.giangnguyen.attendancetracker.auth.token.RefreshTokenRepository;
import static org.mockito.Mockito.mock;
import me.giangnguyen.attendancetracker.auth.exception.InvalidJwtSecretException;
import me.giangnguyen.attendancetracker.common.exception.GlobalExceptionHandler;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestPropertySource(properties = {
        "app.security.jwt.secret=01234567890123456789012345678901",
        "app.frontend.url=http://localhost:5173,http://192.168.1.10:5173"
})
@SpringJUnitWebConfig({SecurityConfig.class, SecurityConfigTests.Endpoints.class, GlobalExceptionHandler.class})
class SecurityConfigTests {
    @EnableWebMvc
    @RestController
    static class Endpoints {
        @GetMapping("/error")
        ResponseEntity<Void> error() {
            return ResponseEntity.badRequest().build();
        }

        @GetMapping("/api/**")
        String endpoint(@AuthenticationPrincipal UUID id) {
            return String.valueOf(id);
        }
    }

    @MockitoBean
    JwtDecoder decoder;
    private MockMvc mvc;

    @ParameterizedTest
    @ValueSource(strings = {"http://localhost:5173", "http://192.168.1.10:5173"})
    void allowsConfiguredFrontendOrigins(String origin) throws Exception {
        mvc.perform(options("/api/v1/auth/login")
                        .header("Origin", origin)
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", origin))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
    }

    @Test
    void rejectsUnlistedPort() throws Exception {
        mvc.perform(options("/api/v1/auth/login")
                        .header("Origin", "http://192.168.1.10:5174")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }
    private final UUID id = UUID.randomUUID();

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        for (String role : new String[]{"ADMIN", "MANAGER", "EMPLOYEE"}) {
            when(decoder.decode(role)).thenReturn(Jwt.withTokenValue(role).header("alg", "HS256")
                    .subject(id.toString()).claim("role", role).build());
        }
    }

    @Test
    void preservesInternalErrorsWhileProtectingDirectRequests() throws Exception {
        mvc.perform(get("/error").with(request -> {
            request.setDispatcherType(DispatcherType.ERROR);
            return request;
        })).andExpect(status().isBadRequest());

        mvc.perform(get("/error")).andExpect(status().isUnauthorized());
    }

    @Test
    void enforcesRolesAcrossVersions() throws Exception {
        mvc.perform(get("/api/v12/admin/users").header("Authorization", "Bearer ADMIN"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v12/admin/users").header("Authorization", "Bearer MANAGER"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("ACCESS_DENIED"));
        mvc.perform(get("/api/v1/manager").header("Authorization", "Bearer MANAGER"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/manager").header("Authorization", "Bearer ADMIN"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/manager/reports").header("Authorization", "Bearer EMPLOYEE"))
                .andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @ValueSource(strings = {"v2.1", "beta", "2026-12"})
    void protectsRoutesWithAnyVersionFormat(String version) throws Exception {
        mvc.perform(get("/api/{version}/admin/users", version).header("Authorization", "Bearer MANAGER"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/{version}/manager/reports", version).header("Authorization", "Bearer ADMIN"))
                .andExpect(status().isForbidden());
    }

    @Test
    void requiresOnlyValidBearerTokenForOtherPaths() throws Exception {
        when(decoder.decode("valid")).thenReturn(Jwt.withTokenValue("valid").header("alg", "HS256")
                .subject(id.toString()).build());
        when(decoder.decode("invalid")).thenThrow(new BadJwtException("Invalid token"));
        mvc.perform(get("/api/v1/users/me")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("AUTHENTICATION_FAILED"));
        mvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer invalid"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("AUTHENTICATION_FAILED"));
        mvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer valid"))
                .andExpect(status().isOk()).andExpect(content().string(id.toString()));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "not-a-uuid", "1-1-1-1-1"})
    void rejectsInvalidSubjectEvenForAdmin(String subject) throws Exception {
        var token = Jwt.withTokenValue("badSubject").header("alg", "HS256").claim("role", "ADMIN");
        if (subject != null) {
            token.subject(subject);
        }
        when(decoder.decode("badSubject")).thenReturn(token.build());

        mvc.perform(get("/api/v1/admin/users").header("Authorization", "Bearer badSubject"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("AUTHENTICATION_FAILED"));
    }

    @Test
    void rejectsShortSecretAndMalformedToken() {
        var config = new SecurityConfig();
        assertThrows(InvalidJwtSecretException.class, () -> config.jwtKey("short"));
        var realDecoder = config.jwtDecoder(config.jwtKey("a".repeat(32)));
        assertThrows(BadJwtException.class, () -> realDecoder.decode("malformed"));
    }

    @Test
    void signsExpiringTokenWithUserIdAndRole() {
        var config = new SecurityConfig();
        var key = config.jwtKey("a".repeat(32));
        var service = new TokenService(config.jwtEncoder(key), config.passwordEncoder(), mock(RefreshTokenRepository.class));
        var jwt = config.jwtDecoder(key).decode(service.generateToken(id, "ADMIN"));
        assertEquals(id.toString(), jwt.getSubject());
        assertEquals("ADMIN", jwt.getClaimAsString("role"));
        assertEquals(jwt.getIssuedAt().plusSeconds(3600), jwt.getExpiresAt());
    }

    @Test
    void verifiesStoredPasswordHash() {
        var config = new SecurityConfig();
        var service = new TokenService(config.jwtEncoder(config.jwtKey("a".repeat(32))), config.passwordEncoder(), mock(RefreshTokenRepository.class));
        var hash = service.hashPassword("example");
        assertTrue(service.matchesPassword("example", hash));
        assertFalse(service.matchesPassword("wrong", hash));
        assertFalse(service.matchesPassword("example", null));
        assertThrows(IllegalArgumentException.class, () -> service.hashPassword(" "));
    }
}
