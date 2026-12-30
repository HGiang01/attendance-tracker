package me.giangnguyen.attendancetracker.support;

import me.giangnguyen.attendancetracker.auth.token.TokenService;
import me.giangnguyen.attendancetracker.common.util.ImageStorageUtil;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.TestSecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

/** Every test rolls back, so nothing is ever deleted from the database or the storage bucket. */
@SpringBootTest
@Transactional
public abstract class AdminTestUsers extends RequestTestUsers {
    protected final UUID admin = UUID.randomUUID();
    @MockitoBean protected ImageStorageUtil imageStorageUtil;
    @Autowired protected TokenService tokenService;
    private MockMvc mvc;

    @BeforeEach
    void setUpAdmin(@Autowired WebApplicationContext context) {
        setupUsers();
        jdbc.update("update users set full_name = 'Trần Đình An' where id = ?", employee);
        copyUser(director, admin, "ADMIN");
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    protected void copyUser(UUID source, UUID id, String role) {
        jdbc.update("""
                insert into users(id, full_name, password_hash, email, citizen_id, position_id, role, manager_id,
                                  default_project_id, default_shift_id, default_work_mode)
                select ?, 'Copy', password_hash, ?, ?, position_id, ?, manager_id,
                       default_project_id, default_shift_id, default_work_mode
                from users where id = ?
                """, id, id + "@example.test",
                "%012d".formatted(Math.floorMod(id.getLeastSignificantBits(), 1_000_000_000_000L)), role, source);
    }

    protected ResultActions call(UUID userId, String role, MockHttpServletRequestBuilder request) throws Exception {
        TestSecurityContextHolder.clearContext();
        return mvc.perform(request.contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenService.generateToken(userId, role)));
    }

    protected ResultActions callAsAdmin(MockHttpServletRequestBuilder request) throws Exception {
        return call(admin, "ADMIN", request);
    }

    protected <T> T valueOf(Class<T> type, String column, UUID userId) {
        return jdbc.queryForObject("select " + column + " from users where id = ?", type, userId);
    }

    protected UUID insertRequest(UUID userId, UUID approver, String start, String end, String... attachmentKeys) {
        UUID form = jdbc.queryForObject("insert into form(type, name) values ('LEAVE', ?) returning id",
                UUID.class, "Leave " + UUID.randomUUID());
        UUID workflow = jdbc.queryForObject("""
                insert into approval_workflows(form_id, name, is_active) values (?, 'Flow', true) returning id
                """, UUID.class, form);
        UUID step = jdbc.queryForObject("""
                insert into approval_steps(workflow_id, step_order, step_type, approval_level)
                values (?, 1, 'LEVEL', 1) returning id
                """, UUID.class, workflow);
        UUID request = jdbc.queryForObject("""
                insert into requests(user_id, form_id, start_at, end_at, attachment_keys)
                values (?, ?, cast(? as timestamptz), cast(? as timestamptz), ?) returning id
                """, UUID.class, userId, form, start, end, attachmentKeys);
        jdbc.update("insert into request_approvals(request_id, step_id, approver_id) values (?, ?, ?)",
                request, step, approver);
        return request;
    }
}
