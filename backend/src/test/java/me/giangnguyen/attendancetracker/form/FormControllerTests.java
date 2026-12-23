package me.giangnguyen.attendancetracker.form;

import me.giangnguyen.attendancetracker.support.RequestTestUsers;
import me.giangnguyen.attendancetracker.auth.token.TokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Transactional
class FormControllerTests extends RequestTestUsers {
    private static final String URL = "/api/v1/forms";
    private MockMvc mvc;
    private String authorization;
    private String body;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context, @Autowired TokenService tokens) {
        setupUsers();
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        authorization = "Bearer " + tokens.generateToken(director, "MANAGER");
        body = """
                {"code":"LEAVE","name":"  Leave %s  "}
                """.formatted(employee);
    }

    @Test
    void createsReadsUpdatesAndDeletesWithoutCreatingAWorkflow(@Autowired TokenService tokens) throws Exception {
        String location = mvc.perform(post(URL).header("Authorization", authorization)
                        .contentType("application/json").content(body))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.configured").value(false))
                .andExpect(jsonPath("$.subName").value("Leave " + employee))
                .andReturn().getResponse().getHeader("Location");
        String reader = "Bearer " + tokens.generateToken(employee, "EMPLOYEE");
        mvc.perform(get(location).header("Authorization", reader))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Leave " + employee));
        mvc.perform(put(location).header("Authorization", authorization)
                        .contentType("application/json").content("""
                                {"code":"LEAVE","name":"Leave","subName":"Annual %s"}
                                """.formatted(employee)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.subName").value("Annual " + employee));
        mvc.perform(get(URL).header("Authorization", reader))
                .andExpect(status().isOk()).andExpect(jsonPath("$[?(@.subName == 'Annual " + employee + "')]").isNotEmpty());
        UUID typeId = UUID.fromString(java.net.URI.create(location).getPath().substring(URL.length() + 1));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM approval_workflows WHERE form_id = ?",
                Integer.class, typeId));
        mvc.perform(delete(location).header("Authorization", authorization)).andExpect(status().isNoContent());
        mvc.perform(get(location).header("Authorization", reader)).andExpect(status().isNotFound());
    }

    @Test
    void rejectsInvalidCodeAndDuplicateSubName() throws Exception {
        mvc.perform(post(URL).header("Authorization", authorization)
                        .contentType("application/json").content(body.replace("LEAVE", "INVALID")))
                .andExpect(status().isBadRequest());
        mvc.perform(post(URL).header("Authorization", authorization)
                        .contentType("application/json").content(body)).andExpect(status().isCreated());
        mvc.perform(post(URL).header("Authorization", authorization)
                        .contentType("application/json").content(body)).andExpect(status().isConflict());
    }

    @Test
    void levelOneCannotWrite(@Autowired TokenService tokens) throws Exception {
        mvc.perform(post(URL).header("Authorization", "Bearer " + tokens.generateToken(manager, "MANAGER"))
                        .contentType("application/json").content(body)).andExpect(status().isForbidden());
    }

    @Test
    void doesNotDeleteUsedType() throws Exception {
        UUID id = jdbc.queryForObject("INSERT INTO form(code, name) VALUES ('LEAVE', ?) RETURNING id",
                UUID.class, "Leave " + employee);
        jdbc.update("INSERT INTO approval_workflows(form_id, name, created_by_id) VALUES (?, 'Test', ?)", id, director);
        mvc.perform(delete(URL + "/" + id).header("Authorization", authorization)).andExpect(status().isConflict());
    }

    @Test
    void searchesBothNamesAndReturnsOnlyAnActiveWorkflowWithSteps(@Autowired TokenService tokens) throws Exception {
        UUID id = jdbc.queryForObject("INSERT INTO form(code, name, sub_name) VALUES ('LEAVE', ?, ?) RETURNING id",
                UUID.class, "Đơn nghỉ " + employee, "Khám bệnh " + employee);
        UUID workflow = jdbc.queryForObject("""
                INSERT INTO approval_workflows(form_id, name, created_by_id, is_active)
                VALUES (?, 'Duyệt phép', ?, true) RETURNING id
                """, UUID.class, id, director);
        mvc.perform(get(URL + "/" + id).header("Authorization", authorization))
                .andExpect(status().isOk()).andExpect(jsonPath("$.configured").value(false));
        jdbc.update("""
                INSERT INTO approval_steps(workflow_id, step_order, step_type, approval_level)
                VALUES (?, 1, 'LEVEL', 1)
                """, workflow);
        mvc.perform(get(URL + "/" + id).header("Authorization", "Bearer " + tokens.generateToken(manager, "MANAGER")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.workflowName").value("Duyệt phép"))
                .andExpect(jsonPath("$.configured").value(true));
        mvc.perform(get(URL + "/" + id).header("Authorization", "Bearer " + tokens.generateToken(employee, "EMPLOYEE")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.workflowName").doesNotExist());
        for (String term : new String[]{"don nghi ", "KHAM BENH "}) {
            mvc.perform(get(URL).param("search", term + employee).header("Authorization", authorization))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                    .andExpect(jsonPath("$[0].workflowName").doesNotHaveJsonPath())
                    .andExpect(jsonPath("$[0].configured").value(true));
        }
        mvc.perform(get(URL).param("search", "%" + employee).header("Authorization", authorization))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }
}
