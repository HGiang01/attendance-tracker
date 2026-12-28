package me.giangnguyen.attendancetracker.consent;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import jakarta.persistence.EntityManager;
import me.giangnguyen.attendancetracker.auth.token.TokenService;
import me.giangnguyen.attendancetracker.common.util.ImageStorageUtil;
import me.giangnguyen.attendancetracker.support.RequestTestUsers;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
class ConsentControllerTests extends RequestTestUsers {
    private static final String URL = "/api/v1/consents/me";
    @MockitoBean ImageStorageUtil imageStorageUtil;
    @Autowired EntityManager entityManager;
    private MockMvc mvc;
    private String token;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context, @Autowired TokenService tokens) {
        setupUsers();
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        token = "Bearer " + tokens.generateToken(employee, "EMPLOYEE");
    }

    @Test
    void withdrawingBlocksAttendanceAndAgreeingAgainKeepsTheHistory() throws Exception {
        expectAttendanceBlocked();

        grant("ACCOUNT", 1).andExpect(status().isOk());
        expectAttendanceBlocked();

        grant("LOCATION_PHOTO", 1).andExpect(status().isOk());
        grant("LOCATION_PHOTO", 1).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].active").value(true));
        // The time of day decides the result here, but it is never the consent error.
        recordAttendance().andExpect(result -> assertEquals(false,
                result.getResponse().getContentAsString().contains("LOCATION_PHOTO_CONSENT_REQUIRED")));

        mvc.perform(patch(URL + "/location-photo/withdraw").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].withdrawnAt").isNotEmpty())
                .andExpect(jsonPath("$[0].active").value(false))
                .andExpect(jsonPath("$[1].active").value(true));
        expectAttendanceBlocked();

        grant("LOCATION_PHOTO", 1).andExpect(status().isOk());
        mvc.perform(get(URL).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].active").value(true))
                .andExpect(jsonPath("$[1].withdrawnAt").isNotEmpty());
    }

    @Test
    void rejectsOtherVersionsAndUnknownPurposes() throws Exception {
        grant("LOCATION_PHOTO", 2).andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("CONSENT_VERSION_OUTDATED"));
        grant("OTHER", 1).andExpect(status().isBadRequest());
        mvc.perform(get(URL)).andExpect(status().isUnauthorized());
        assertEquals(0, countConsents());
    }

    @Test
    void anAgreementToAnOlderVersionDoesNotAllowAttendance() throws Exception {
        // Version 9 stands in for any version other than the current one.
        jdbc.update("insert into user_consents(user_id, purpose, version) values (?, 'LOCATION_PHOTO', 9)", employee);
        expectAttendanceBlocked();
        mvc.perform(get(URL).header("Authorization", token)).andExpect(jsonPath("$[0].active").value(false));
    }

    @Test
    void deletingTheUserDeletesEveryConsent() throws Exception {
        grant("ACCOUNT", 1).andExpect(status().isOk());
        entityManager.flush();
        assertEquals(1, countConsents());
        jdbc.update("delete from users where id = ?", employee);
        assertEquals(0, countConsents());
    }

    private int countConsents() {
        return jdbc.queryForObject("select count(*) from user_consents where user_id = ?", Integer.class, employee);
    }

    private void expectAttendanceBlocked() throws Exception {
        recordAttendance().andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("LOCATION_PHOTO_CONSENT_REQUIRED"));
    }

    private ResultActions recordAttendance() throws Exception {
        return mvc.perform(multipart("/api/v1/attendance/me").param("latitude", "10").param("longitude", "106")
                .header("Authorization", token));
    }

    private ResultActions grant(String purpose, int version) throws Exception {
        return mvc.perform(post(URL).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .content("{\"purpose\":\"%s\",\"version\":%d}".formatted(purpose, version)));
    }
}
