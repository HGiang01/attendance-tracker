package me.giangnguyen.attendancetracker.workflow;

import me.giangnguyen.attendancetracker.support.RequestTestUsers;
import me.giangnguyen.attendancetracker.form.FormService;
import me.giangnguyen.attendancetracker.request.RequestSubmissionService;
import me.giangnguyen.attendancetracker.request.ApprovalInboxService;
import me.giangnguyen.attendancetracker.workflow.dto.WorkflowRule;
import me.giangnguyen.attendancetracker.workflow.dto.UpdateWorkflowRequest;
import me.giangnguyen.attendancetracker.request.dto.RequestDraft;
import me.giangnguyen.attendancetracker.request.dto.SubmitRequest;
import me.giangnguyen.attendancetracker.auth.token.TokenService;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
@WithMockUser(roles = "MANAGER")
class WorkflowTests extends RequestTestUsers {
    @Autowired ApprovalInboxService inbox;
    @Autowired WorkflowService workflows;
    @Autowired RequestSubmissionService submissions;
    @Autowired FormService forms;
    UUID leave;

    @BeforeEach
    void setup() {
        setupUsers();
        leave = jdbc.queryForObject("""
                insert into form(code, name, sub_name) values ('LEAVE', ?, null) returning id
                """, UUID.class, "Leave " + employee);
    }

    RequestDraft draft() {
        return new RequestDraft(leave, OffsetDateTime.parse("2040-02-01T08:00+07:00"),
                OffsetDateTime.parse("2040-02-01T17:00+07:00"), "Test", null, null, List.of());
    }

    void publish(WorkflowRule... rules) {
        var current = workflows.get(director, leave);
        workflows.save(director, leave, new UpdateWorkflowRequest(current.workflowId(), "Test", List.of(rules)));
    }

    @Test
    void levelOneCannotReadOrPublish() {
        publish(new WorkflowRule("LEVEL", null, null, 1));
        assertThrows(AccessDeniedException.class, () -> workflows.get(manager, leave));
        assertThrows(AccessDeniedException.class, () -> workflows.save(manager, leave,
                new UpdateWorkflowRequest(null, "Test", List.of(new WorkflowRule("LEVEL", null, null, 1)))));
    }

    @Test
    void noGeneratedWorkflowAndNoImplicitManagerFallback() {
        var type = forms.list(director, "").stream().filter(t -> t.id().equals(leave)).findFirst().orElseThrow();
        assertEquals(type.name(), type.subName());
        assertFalse(type.configured());
        assertThrows(ResponseStatusException.class, () -> submissions.preview(employee, draft()));
    }

    @Test
    void firstMatchUsesWorkingHoursAndAssignsOneChosenApprover() {
        publish(new WorkflowRule("DURATION", ">", BigDecimal.valueOf(8), 1),
                new WorkflowRule("DURATION", ">=", BigDecimal.valueOf(8), 2),
                new WorkflowRule("COUNT", "=", BigDecimal.ONE, 1),
                new WorkflowRule("LEVEL", null, null, 1));
        var preview = submissions.preview(employee, draft());
        assertEquals(0, BigDecimal.valueOf(8).compareTo(preview.hours()));
        assertEquals(2, preview.approvalLevel());
        assertTrue(preview.approvers().stream().anyMatch(a -> a.id().equals(director)));
        UUID request = submissions.submit(employee, new SubmitRequest(draft(), director));
        assertEquals(1, jdbc.queryForObject("select count(*) from request_approvals where request_id = ?", Integer.class, request));
        publish(new WorkflowRule("LEVEL", null, null, 1));
        assertTrue(inbox.pending(manager).isEmpty());
        inbox.decide(director, inbox.pending(director).getFirst().id(), true);
        assertTrue(inbox.pending(director).isEmpty());
        assertEquals("APPROVED", jdbc.queryForObject("select status from requests where id = ? and closed_at is not null", String.class, request));
    }

    @Test
    void rejectsWrongLevelAfterWorkflowChange() {
        publish(new WorkflowRule("LEVEL", null, null, 1));
        assertEquals(1, submissions.preview(employee, draft()).approvalLevel());
        publish(new WorkflowRule("LEVEL", null, null, 2));
        assertThrows(ResponseStatusException.class, () -> submissions.submit(employee, new SubmitRequest(draft(), manager)));
        assertEquals(0, jdbc.queryForObject("select count(*) from requests where user_id = ?", Integer.class, employee));
    }

    @Test
    void cannotSelectSelf() {
        publish(new WorkflowRule("LEVEL", null, null, 1));
        assertThrows(ResponseStatusException.class, () -> submissions.submit(manager, new SubmitRequest(draft(), manager)));
    }

    @Test
    void unmatchedRulesBlockSubmission() {
        publish(new WorkflowRule("DURATION", ">", BigDecimal.TEN, 2));
        assertThrows(ResponseStatusException.class, () -> submissions.submit(employee, new SubmitRequest(draft(), manager)));
    }

    @Test
    void selectingAnotherManagerOfTheSameLevelDoesNotRouteToTheDirectManager() {
        publish(new WorkflowRule("LEVEL", null, null, 1));
        UUID other = UUID.randomUUID();
        jdbc.update("""
                insert into users(id, full_name, password_hash, email, citizen_id, position_id, role,
                                  manager_id, default_project_id, default_shift_id, default_work_mode)
                select ?, 'Other', 'test', ?, ?, position_id, role, manager_id, default_project_id,
                       default_shift_id, default_work_mode from users where id = ?
                """, other, other + "@example.test", "%012d".formatted(Math.floorMod(other.getLeastSignificantBits(),
                        1_000_000_000_000L)), manager);
        submissions.submit(employee, new SubmitRequest(draft(), other));
        assertTrue(inbox.pending(manager).isEmpty());
        UUID approval = inbox.pending(other).getFirst().id();
        assertThrows(ResponseStatusException.class, () -> inbox.decide(manager, approval, true));
    }

    @Test
    void exemptDirectorDoesNotSubmit() {
        assertThrows(AccessDeniedException.class, () -> submissions.preview(director, draft()));
    }

    @Test
    void countIncludesCurrentRequestAndRejectionIsFinal() {
        publish(new WorkflowRule("COUNT", "=", BigDecimal.ONE, 2), new WorkflowRule("LEVEL", null, null, 1));
        UUID id = submissions.submit(employee, new SubmitRequest(draft(), director));
        inbox.decide(director, inbox.pending(director).getFirst().id(), false);
        assertEquals("REJECTED", jdbc.queryForObject("select status from requests where id = ?", String.class, id));
        assertTrue(inbox.pending(manager).isEmpty());
    }

    @Test
    void apiAcceptsOnlyTheEmployeeSelection(@Autowired WebApplicationContext context, @Autowired TokenService tokens)
            throws Exception {
        publish(new WorkflowRule("LEVEL", null, null, 1));
        var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        var token = "Bearer " + tokens.generateToken(employee, "EMPLOYEE");
        String draft = """
                {"requestTypeId":"%s","startAt":"2040-02-01T08:00:00+07:00",
                 "endAt":"2040-02-01T17:00:00+07:00","evidenceUrls":[]}
                """.formatted(leave);
        mvc.perform(post("/api/v1/requests/preview").header("Authorization", token)
                        .contentType("application/json").content(draft))
                .andExpect(status().isOk()).andExpect(jsonPath("$.approvalLevel").value(1));
        mvc.perform(post("/api/v1/requests").header("Authorization", token)
                        .contentType("application/json").content("""
                                {"draft":%s,"approverId":"%s"}
                                """.formatted(draft, manager)))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/v1/approvals").header("Authorization", "Bearer " + tokens.generateToken(manager, "MANAGER")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].code").value("LEAVE"));
    }

    @Test
    void migratesExistingPendingLeaveWithoutGeneratingAnActiveWorkflow() throws Exception {
        // The test transaction rolls back the isolated schema, including all DDL.
        jdbc.execute("CREATE SCHEMA request_v10_fixture");
        jdbc.execute("SET LOCAL search_path TO request_v10_fixture");
        for (String file : List.of(
                "V1__init_db.sql",
                "V2__work_mode_per_work_day.sql",
                "V3__enable_unaccent.sql",
                "V4__attendance_slots.sql",
                "V5__shift_working_days.sql",
                "V6__work_day_completion.sql",
                "V7__attendance_by_position_level.sql",
                "V8__update_punch_statuses.sql",
                "V9__work_day_statuses.sql",
                "V10__single_approval.sql")) {
            String sql = new ClassPathResource("db/migration/" + file).getContentAsString(StandardCharsets.UTF_8);
            jdbc.execute(sql.replaceAll("(?m)^(BEGIN|COMMIT);", ""));
        }
        setupUsers();
        UUID category = jdbc.queryForObject("insert into leave_types(name) values ('Annual') returning id", UUID.class);
        UUID id = jdbc.queryForObject("""
                insert into requests(user_id, request_type_id, request_type, leave_type_id, start_date, end_date, duration_hours)
                select ?, id, code, ?, date '2040-02-01', date '2040-02-01', 8 from request_types where code = 'LEAVE'
                returning id
                """, UUID.class, employee, category);
        jdbc.execute(new ClassPathResource("db/migration/V11__request_routing.sql").getContentAsString(StandardCharsets.UTF_8));
        jdbc.execute(new ClassPathResource("db/migration/V12__form_catalog.sql").getContentAsString(StandardCharsets.UTF_8));
        assertEquals(manager, jdbc.queryForObject("select approver_id from request_approvals where request_id = ?", UUID.class, id));
        assertEquals("Annual", jdbc.queryForObject("""
                select t.sub_name from form t join requests r on t.id = r.form_id where r.id = ?
                """, String.class, id));
        assertEquals(0, jdbc.queryForObject("select count(*) from approval_workflows where is_active", Integer.class));
    }
}
