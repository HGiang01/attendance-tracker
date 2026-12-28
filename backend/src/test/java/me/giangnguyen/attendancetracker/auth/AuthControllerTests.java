package me.giangnguyen.attendancetracker.auth;

import me.giangnguyen.attendancetracker.auth.dto.LoginRequest;
import me.giangnguyen.attendancetracker.auth.token.TokenService;
import me.giangnguyen.attendancetracker.auth.dto.LoginResponse;
import me.giangnguyen.attendancetracker.auth.dto.SignupRequest;
import me.giangnguyen.attendancetracker.auth.exception.InvalidCredentialsException;
import me.giangnguyen.attendancetracker.user.exception.InactiveUserException;
import me.giangnguyen.attendancetracker.common.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuthControllerTests {
    private final AuthService service = mock(AuthService.class);
    private final TokenService tokens = mock(TokenService.class, CALLS_REAL_METHODS);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new AuthController(service, tokens))
            .setControllerAdvice(new GlobalExceptionHandler()).build();

    @Test
    void refreshAndLogoutUseHttpOnlyCookieWithoutBearerToken() throws Exception {
        var cookie = new jakarta.servlet.http.Cookie("refresh_token", "secret");
        when(service.refresh("secret")).thenReturn(new LoginResponse("access", null));
        mvc.perform(post("/api/v1/auth/refresh").cookie(cookie))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().json("{\"access_token\":\"access\"}"))
                .andExpect(header().doesNotExist("Set-Cookie"));
        mvc.perform(post("/api/v1/auth/logout").cookie(cookie))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge("refresh_token", 0))
                .andExpect(cookie().path("refresh_token", "/api/v1/auth"))
                .andExpect(cookie().httpOnly("refresh_token", true));
        verify(service).logout("secret");
    }

    private static final String SIGNUP_FORM = """
                {"full_name":"An","citizen_id":"012345678901","password":"secret","email":"an@example.com",
                 "position_id":"a5000000-0000-4000-8000-000000000003",
                 "manager_id":"a5000000-0000-4000-8000-000000000001","default_work_mode":"FIELD",
                 "default_shift_id":"a5000000-0000-4000-8000-000000000004",
                 "default_project_id":"a5000000-0000-4000-8000-000000000002","consent_version":"1"}
                """;

    @Test
    void rejectsMissingBodyAndMalformedJson() throws Exception {
        mvc.perform(post("/api/v1/auth/login"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_REQUEST_BODY"))
                .andExpect(jsonPath("$.detail").value("Request body is missing or invalid"));

        mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_REQUEST_BODY"));
        verifyNoInteractions(service);
    }

    @Test
    void hidesDatabaseDetailsOnSignupConflict() throws Exception {
        doThrow(new DataIntegrityViolationException("internal SQL details")).when(service).signup(any());

        mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON).content(SIGNUP_FORM))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("DATA_CONFLICT"))
                .andExpect(jsonPath("$.detail").value("Unable to save the supplied data"));
    }

    @Test
    void acceptsSignupFormAndRejectsMissingFields() throws Exception {
        mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON).content(SIGNUP_FORM))
                .andExpect(status().isCreated());

        for (String field : new String[]{"position_id", "default_project_id", "default_shift_id", "consent_version"}) {
            String incomplete = SIGNUP_FORM.replace(field, "missing");
            mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON).content(incomplete))
                    .andExpect(status().isBadRequest());
        }

        mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        verify(service).signup(any(SignupRequest.class));
    }

    @Test
    void acceptsSignupWithoutManager() throws Exception {
        String form = SIGNUP_FORM.replace("\"manager_id\":\"a5000000-0000-4000-8000-000000000001\",", "");
        mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON).content(form))
                .andExpect(status().isCreated());
        verify(service).signup(argThat(request -> request.managerId() == null));
    }

    @Test
    void validatesOptionalSignupPhone() throws Exception {
        String form = SIGNUP_FORM.replace("{", "{\"phone_number\":\"+84912345678\",");
        mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON).content(form))
                .andExpect(status().isCreated());
        verify(service).signup(argThat(request -> "+84912345678".equals(request.phoneNumber())));

        mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content(form.replace("+84912345678", "123")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void distinguishesInvalidCredentialsFromInactiveAccounts() throws Exception {
        when(service.login(any(), any())).thenThrow(new InvalidCredentialsException(), new InactiveUserException());
        String body = """
                {"account":"an@example.com","password":"secret"}
                """;

        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("INVALID_CREDENTIALS"))
                .andExpect(header().doesNotExist("Set-Cookie"));

        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("USER_INACTIVE"))
                .andExpect(header().doesNotExist("Set-Cookie"));
    }

    @Test
    void preservesExistingRefreshCookie() throws Exception {
        when(service.login(new LoginRequest("012345678901", "secret"), "current"))
                .thenReturn(new LoginResponse("access", null));
        mvc.perform(post("/api/v1/auth/login")
                        .cookie(new jakarta.servlet.http.Cookie("refresh_token", "current"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"account":"012345678901","password":"secret"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.access_token").value("access"))
                .andExpect(header().doesNotExist("Set-Cookie"));
    }

    @Test
    void returnsAccessTokenAndSetsPrivateRefreshCookie() throws Exception {
        when(service.login(new LoginRequest("012345678901", "secret"), null)).thenReturn(new LoginResponse("access", "refresh"));
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
                {"account":"012345678901","password":"secret"}
                """)).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.access_token").value("access"))
                .andExpect(jsonPath("$.refresh_token").doesNotExist())
                .andExpect(cookie().value("refresh_token", "refresh"))
                .andExpect(cookie().httpOnly("refresh_token", true))
                .andExpect(cookie().secure("refresh_token", true))
                .andExpect(cookie().path("refresh_token", "/api/v1/auth"))
                .andExpect(cookie().maxAge("refresh_token", 2592000))
                .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.containsString("SameSite=Strict")));
    }
}
