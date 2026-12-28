package me.giangnguyen.attendancetracker.form;

import me.giangnguyen.attendancetracker.support.RequestTestUsers;
import me.giangnguyen.attendancetracker.auth.token.TokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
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
                {"type":"LEAVE","name":"  Leave %s  "}
                """.formatted(employee);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"limitValue\":234}",
            "{\"limitUnit\":\"DAY\"}",
            "{\"limitPeriod\":\"PER_YEAR\"}",
            "{\"limitValue\":12,\"limitUnit\":\"DAY\"}",
            "{\"limitValue\":12,\"limitPeriod\":\"PER_YEAR\"}",
            "{\"limitUnit\":\"DAY\",\"limitPeriod\":\"PER_YEAR\"}",
            "{\"limitValue\":12,\"limitUnit\":\"DAY\",\"limitPeriod\":\"BY_AGREEMENT\"}"
    })
    void rejectsInvalidLimitsOnCreateAndUpdate(String policy) throws Exception {
        String invalid = """
                {"type":"LEAVE","name":"Invalid %s","policy":%s}
                """.formatted(employee, policy);
        mvc.perform(post(URL).header("Authorization", authorization)
                        .contentType("application/json").content(invalid))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_FORM_LIMIT"));
        String location = mvc.perform(post(URL).header("Authorization", authorization)
                        .contentType("application/json").content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
        mvc.perform(put(location).header("Authorization", authorization)
                        .contentType("application/json").content(invalid))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_FORM_LIMIT"));
        mvc.perform(get(location).header("Authorization", authorization))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Leave " + employee))
                .andExpect(jsonPath("$.policy").doesNotExist());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"description\":\"Optional\"}",
            "{\"limitPeriod\":\"BY_AGREEMENT\"}",
            "{\"limitValue\":1,\"limitUnit\":\"DAY\",\"limitPeriod\":\"PER_EVENT\"}"
    })
    void acceptsPolicyWithoutLegalBasis(String policy) throws Exception {
        mvc.perform(post(URL).header("Authorization", authorization)
                        .contentType("application/json").content("""
                                {"type":"LEAVE","name":"Valid %s","policy":%s}
                                """.formatted(employee, policy)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.policy").exists());
    }

    @Test
    void savesPolicyWithoutDescriptionAndDeletesItWithForm() throws Exception {
        String location = mvc.perform(post(URL).header("Authorization", authorization)
                        .contentType("application/json").content("""
                                {"type":"LEAVE","name":"Annual %s","policy":{
                                    "description":null,"limitValue":12.5,"limitUnit":"DAY",
                                    "limitPeriod":"PER_YEAR","legalBasis":" Article 113 "}}
                                """.formatted(employee)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.policy.description").doesNotExist())
                .andExpect(jsonPath("$.policy.limitValue").value(12.5))
                .andReturn().getResponse().getHeader("Location");
        UUID id = UUID.fromString(location.substring(location.lastIndexOf('/') + 1));
        String count = "SELECT count(*) FROM form_policy WHERE form_id = ? AND description IS NULL";
        assertEquals(1, jdbc.queryForObject(count, Integer.class, id));
        mvc.perform(get(location).header("Authorization", authorization))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.policy.limitUnit").value("DAY"))
                .andExpect(jsonPath("$.policy.limitPeriod").value("PER_YEAR"))
                .andExpect(jsonPath("$.policy.legalBasis").value("Article 113"));
        mvc.perform(delete(location).header("Authorization", authorization)).andExpect(status().isNoContent());
        assertEquals(0, jdbc.queryForObject(count, Integer.class, id));
    }

    @Test
    void addsUpdatesPreservesAndClearsPolicyOnExistingForm() throws Exception {
        String location = mvc.perform(post(URL).header("Authorization", authorization)
                        .contentType("application/json").content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
        String update = """
                {"type":"LEAVE","name":"Leave %s","policy":{
                    "limitValue":12,"limitUnit":"DAY","limitPeriod":"PER_YEAR","description":"Annual"}}
                """.formatted(employee);
        mvc.perform(put(location).header("Authorization", authorization)
                        .contentType("application/json").content(update))
                .andExpect(status().isOk()).andExpect(jsonPath("$.policy.limitValue").value(12));
        mvc.perform(put(location).header("Authorization", authorization)
                        .contentType("application/json").content(update.replace(":12,", ":14,")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.policy.limitValue").value(14));
        mvc.perform(put(location).header("Authorization", authorization)
                        .contentType("application/json").content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.policy.limitValue").value(14));
        mvc.perform(put(location).header("Authorization", authorization)
                        .contentType("application/json").content("""
                                {"type":"LEAVE","name":"Leave %s","policy":{}}
                                """.formatted(employee)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.policy").doesNotExist());
        mvc.perform(get(location).header("Authorization", authorization))
                .andExpect(status().isOk()).andExpect(jsonPath("$.policy").doesNotExist());
    }

    @ParameterizedTest
    @CsvSource({
            "LEAVE,DAY,12,PER_YEAR,OK",
            "LATE_EARLY,MINUTE,45,PER_MONTH,OK",
            "ATTENDANCE_ADJUSTMENT,COUNT,2,PER_MONTH,OK",
            "BUSINESS_TRIP,DAY,3,PER_EVENT,OK",
            "FIELD,HOUR,4,PER_WEEK,OK",
            "OVERTIME,HOUR,40,PER_MONTH,OK",
            "LEAVE,MINUTE,1,PER_DAY,UNSUPPORTED_FORM_UNIT",
            "ATTENDANCE_ADJUSTMENT,HOUR,1,PER_WEEK,UNSUPPORTED_FORM_UNIT",
            "BUSINESS_TRIP,HOUR,4,PER_WEEK,UNSUPPORTED_FORM_UNIT",
            "OVERTIME,DAY,1,PER_YEAR,UNSUPPORTED_FORM_UNIT",
            "FIELD,COUNT,1.5,PER_MONTH,INVALID_FORM_COUNT",
            "LATE_EARLY,COUNT,1,PER_EVENT,INVALID_FORM_COUNT"
    })
    void validatesUnitForType(String type, String unit, String value, String period, String expected) throws Exception {
        String payload = """
                {"type":"%s","name":"Policy %s","policy":{"limitValue":%s,"limitUnit":"%s","limitPeriod":"%s"}}
                """.formatted(type, employee, value, unit, period);
        var result = mvc.perform(post(URL).header("Authorization", authorization)
                .contentType("application/json").content(payload));
        if ("OK".equals(expected)) {
            result.andExpect(status().isCreated()).andExpect(jsonPath("$.policy.limitUnit").value(unit));
        } else {
            result.andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value(expected));
        }
    }

    @Test
    void skipsBlankPolicy() throws Exception {
        mvc.perform(post(URL).header("Authorization", authorization)
                        .contentType("application/json").content("""
                                {"type":"LEAVE","name":"Blank %s","policy":{"description":"  ","legalBasis":""}}
                                """.formatted(employee)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.policy").doesNotExist());
    }

    @Test
    void createsReadsUpdatesAndDeletesWithoutCreatingAWorkflow(@Autowired TokenService tokens) throws Exception {
        String location = mvc.perform(post(URL).header("Authorization", authorization)
                        .contentType("application/json").content(body))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.configured").value(false))
                .andExpect(jsonPath("$.name").value("Leave " + employee))
                .andReturn().getResponse().getHeader("Location");
        String reader = "Bearer " + tokens.generateToken(employee, "EMPLOYEE");
        mvc.perform(get(location).header("Authorization", reader))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Leave " + employee));
        mvc.perform(put(location).header("Authorization", authorization)
                        .contentType("application/json").content("""
                                {"type":"LEAVE","name":"Annual %s"}
                                """.formatted(employee)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Annual " + employee));
        mvc.perform(get(URL).header("Authorization", reader))
                .andExpect(status().isOk()).andExpect(jsonPath("$[?(@.name == 'Annual " + employee + "')]").isNotEmpty());
        UUID typeId = UUID.fromString(java.net.URI.create(location).getPath().substring(URL.length() + 1));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM approval_workflows WHERE form_id = ?",
                Integer.class, typeId));
        mvc.perform(delete(location).header("Authorization", authorization)).andExpect(status().isNoContent());
        mvc.perform(get(location).header("Authorization", reader)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("FORM_NOT_FOUND"));
    }

    @Test
    void updateExcludesCurrentFormButRejectsAnotherFormsName() throws Exception {
        String location = mvc.perform(post(URL).header("Authorization", authorization)
                        .contentType("application/json").content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
        mvc.perform(put(location).header("Authorization", authorization)
                        .contentType("application/json").content(body)).andExpect(status().isOk());

        String other = body.replace("Leave", "Annual");
        mvc.perform(post(URL).header("Authorization", authorization)
                        .contentType("application/json").content(other)).andExpect(status().isCreated());
        mvc.perform(put(location).header("Authorization", authorization)
                        .contentType("application/json").content(other)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("FORM_ALREADY_EXISTS"));
    }

    @Test
    void rejectsInvalidTypeAndDuplicateNameWithinType() throws Exception {
        mvc.perform(post(URL).header("Authorization", authorization)
                        .contentType("application/json").content(body.replace("LEAVE", "INVALID")))
                .andExpect(status().isBadRequest());
        mvc.perform(post(URL).header("Authorization", authorization)
                        .contentType("application/json").content(body)).andExpect(status().isCreated());
        mvc.perform(post(URL).header("Authorization", authorization)
                        .contentType("application/json").content(body.replace("LEAVE", "FIELD")))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.type").value("FIELD"));
        mvc.perform(post(URL).header("Authorization", authorization)
                        .contentType("application/json").content(body)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("FORM_ALREADY_EXISTS"));
    }

    @Test
    void levelOneCannotWrite(@Autowired TokenService tokens) throws Exception {
        mvc.perform(post(URL).header("Authorization", "Bearer " + tokens.generateToken(manager, "MANAGER"))
                        .contentType("application/json").content(body)).andExpect(status().isForbidden());
    }

    @Test
    void deletesWorkflowsAndStepsWithFormUnlessRequestsExist() throws Exception {
        UUID id = jdbc.queryForObject("INSERT INTO form(type, name) VALUES ('LEAVE', ?) RETURNING id",
                UUID.class, "Leave " + employee);
        UUID workflow = jdbc.queryForObject("""
                INSERT INTO approval_workflows(form_id, name, created_by_id) VALUES (?, 'Test', ?) RETURNING id
                """, UUID.class, id, director);
        jdbc.update("""
                INSERT INTO approval_steps(workflow_id, step_order, step_type, approval_level)
                VALUES (?, 1, 'LEVEL', 1)
                """, workflow);
        mvc.perform(put(URL + "/" + id).header("Authorization", authorization)
                        .contentType("application/json").content(body.replace("LEAVE", "FIELD")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("FORM_IN_USE"));
        UUID request = jdbc.queryForObject("""
                INSERT INTO requests(user_id, form_id, start_at, end_at)
                VALUES (?, ?, now(), now() + interval '1 hour') RETURNING id
                """, UUID.class, employee, id);
        mvc.perform(delete(URL + "/" + id).header("Authorization", authorization))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("FORM_IN_USE"));

        jdbc.update("DELETE FROM requests WHERE id = ?", request);
        mvc.perform(delete(URL + "/" + id).header("Authorization", authorization)).andExpect(status().isNoContent());
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM approval_workflows WHERE id = ?",
                Integer.class, workflow));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM approval_steps WHERE workflow_id = ?",
                Integer.class, workflow));
    }

    @Test
    void searchesNameAndReturnsOnlyAnActiveWorkflowWithSteps(@Autowired TokenService tokens) throws Exception {
        UUID id = jdbc.queryForObject("INSERT INTO form(type, name) VALUES ('LEAVE', ?) RETURNING id",
                UUID.class, "Khám bệnh " + employee);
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
        for (String term : new String[]{"kham benh ", "KHAM BENH "}) {
            mvc.perform(get(URL).param("search", term + employee).header("Authorization", authorization))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                    .andExpect(jsonPath("$[0].workflowName").doesNotHaveJsonPath())
                    .andExpect(jsonPath("$[0].configured").value(true));
        }
        mvc.perform(get(URL).param("search", "%" + employee).header("Authorization", authorization))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }
}
