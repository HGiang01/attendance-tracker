package me.giangnguyen.attendancetracker.auth;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class SignupOptionsTests {
    @Test
    void anonymousSignupCanReadOptionsButNotProfiles(@Autowired WebApplicationContext context) throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        mvc.perform(get("/api/v1/auth/signup-options"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.managers").isArray())
                .andExpect(jsonPath("$.positions").isArray())
                .andExpect(jsonPath("$.projects").isArray())
                .andExpect(jsonPath("$.projects[*].location").doesNotExist())
                .andExpect(jsonPath("$.projects[*].createdById").doesNotExist())
                .andExpect(jsonPath("$.managers[*].position").doesNotExist())
                .andExpect(jsonPath("$.managers[*].email").doesNotExist())
                .andExpect(jsonPath("$.positions[?(@.level nin [0,1,2])]").doesNotExist())
                .andExpect(jsonPath("$.managers[?(@.level nin [1,2])]").doesNotExist());
        mvc.perform(get("/api/v1/users/me")).andExpect(status().isUnauthorized());
    }
}
