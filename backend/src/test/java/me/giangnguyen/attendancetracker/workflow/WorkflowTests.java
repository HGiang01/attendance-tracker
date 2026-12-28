package me.giangnguyen.attendancetracker.workflow;

import me.giangnguyen.attendancetracker.support.RequestTestUsers;
import me.giangnguyen.attendancetracker.form.FormService;
import me.giangnguyen.attendancetracker.request.dto.RequestLimitQuery;
import me.giangnguyen.attendancetracker.request.limit.RequestLimitService;
import me.giangnguyen.attendancetracker.request.RequestService;
import me.giangnguyen.attendancetracker.workflow.dto.WorkflowRule;
import me.giangnguyen.attendancetracker.workflow.dto.UpdateWorkflowRequest;
import me.giangnguyen.attendancetracker.request.dto.RequestPreviewRequest;
import me.giangnguyen.attendancetracker.request.dto.CreateRequest;
import me.giangnguyen.attendancetracker.request.exception.InvalidApproverException;
import me.giangnguyen.attendancetracker.request.exception.PendingApprovalNotFoundException;
import me.giangnguyen.attendancetracker.request.exception.RequestScheduleConflictException;
import me.giangnguyen.attendancetracker.workflow.exception.InvalidWorkflowException;
import me.giangnguyen.attendancetracker.workflow.exception.NoMatchingWorkflowRuleException;
import me.giangnguyen.attendancetracker.workflow.exception.WorkflowConflictException;
import me.giangnguyen.attendancetracker.auth.token.TokenService;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
@WithMockUser(roles = "MANAGER")
class WorkflowTests extends RequestTestUsers {
    @Autowired WorkflowService workflows;
    @Autowired RequestService requestService;
    @Autowired FormService forms;
    UUID leave;

    @BeforeEach
    void setup() {
        setupUsers();
        leave = jdbc.queryForObject("""
                insert into form(type, name) values ('LEAVE', ?) returning id
                """, UUID.class, "Leave " + employee);
    }

    RequestPreviewRequest draft() {
        return new RequestPreviewRequest(leave, OffsetDateTime.parse("2040-02-01T08:00+07:00"),
                OffsetDateTime.parse("2040-02-01T17:00+07:00"), null, null);
    }

    private CreateRequest createRequest(RequestPreviewRequest draft, UUID approverId) {
        return new CreateRequest(draft.formId(), draft.startAt(), draft.endAt(), draft.projectId(), draft.shiftId(),
                "Test", approverId);
    }

    void publish(WorkflowRule... rules) {
        var current = workflows.get(director, leave);
        workflows.save(director, leave, new UpdateWorkflowRequest(current.workflowId(), "Test", List.of(rules)));
    }

    @Test
    void countsEachRequestOnceInItsStartMonthWithoutBlockingSubmission(@Autowired RequestLimitService limits) {
        publish(new WorkflowRule("LEVEL", null, null, 1));
        jdbc.update("""
                insert into form_policy(form_id, limit_value, limit_unit, limit_period)
                values (?, 1, 'COUNT', 'PER_MONTH')
                """, leave);
        var first = draft();
        var next = new RequestPreviewRequest(leave, first.startAt().plusDays(1), first.endAt().plusMonths(1),
                null, null);
        var check = new RequestLimitQuery(leave, next.startAt(), next.endAt(), null, null);
        assertFalse(limits.getLimit(employee, check).exceeded());
        requestService.create(employee, createRequest(first, manager), null);
        assertTrue(limits.getLimit(employee, check).exceeded());
        requestService.decide(manager, requestService.getPendingApprovals(manager).getFirst().id(), true);
        var warning = limits.getLimit(employee, check);
        assertEquals(BigDecimal.ONE, warning.used());
        assertEquals(BigDecimal.ONE, warning.requested());
        assertTrue(warning.exceeded());
        assertNotNull(requestService.create(employee, createRequest(next, manager), null));
        var march = limits.getLimit(employee, new RequestLimitQuery(leave, next.startAt().plusMonths(1),
                next.endAt().plusDays(1), null, null));
        assertEquals(BigDecimal.ZERO, march.used());
        assertFalse(march.exceeded());
        requestService.decide(manager, requestService.getPendingApprovals(manager).getFirst().id(), false);
        assertEquals(BigDecimal.ONE, limits.getLimit(employee, check).used());
    }

    @Test
    void dayLimitCountsWholeLeaveDaysWhateverTheTime(@Autowired RequestLimitService limits) {
        jdbc.update("""
                insert into form_policy(form_id, limit_value, limit_unit, limit_period)
                values (?, 1, 'DAY', 'PER_EVENT')
                """, leave);
        var start = draft().startAt();
        var oneDay = new RequestLimitQuery(leave, start, start.plusHours(5), null, null);
        assertFalse(limits.getLimit(employee, oneDay).exceeded());
        var warning = limits.getLimit(employee, new RequestLimitQuery(leave, start, start.plusDays(1).minusHours(3), null, null));
        assertTrue(warning.exceeded());
        assertEquals(0, BigDecimal.TWO.compareTo(warning.requested()));
    }

    @Test
    void checksEachCalendarMonthSeparately(@Autowired RequestLimitService limits) {
        jdbc.update("""
                insert into form_policy(form_id, limit_value, limit_unit, limit_period)
                values (?, 1, 'DAY', 'PER_MONTH')
                """, leave);
        var start = draft().startAt().minusDays(1);
        var end = draft().endAt();
        assertFalse(limits.getLimit(employee, new RequestLimitQuery(leave, start, end, null, null)).exceeded());
        var warning = limits.getLimit(employee, new RequestLimitQuery(leave, start, end.plusDays(1), null, null));
        assertTrue(warning.exceeded());
        assertEquals(end.toLocalDate(), warning.periodStart());
        assertEquals(0, BigDecimal.valueOf(2).compareTo(warning.requested()));
    }

    private List<Integer> approveLeave(int firstDay, int lastDay) {
        var request = new RequestPreviewRequest(leave, draft().startAt().withDayOfMonth(firstDay),
                draft().endAt().withDayOfMonth(lastDay), null, null);
        requestService.create(employee, createRequest(request, manager), null);
        requestService.decide(manager, requestService.getPendingApprovals(manager).getFirst().id(), true);
        return jdbc.queryForList("""
                select worked_minutes from work_days
                where user_id = ? and extract(day from work_date) between ? and ? order by work_date
                """, Integer.class, employee, firstDay, lastDay);
    }

    @Test
    void creditsLeaveOnlyUntilTheLimitIsUsedUp() {
        publish(new WorkflowRule("LEVEL", null, null, 1));
        jdbc.update("""
                insert into form_policy(form_id, limit_value, limit_unit, limit_period)
                values (?, 2.5, 'DAY', 'PER_MONTH')
                """, leave);
        // The later dates are approved first, so they use the limit first.
        assertEquals(List.of(480), approveLeave(9, 9));
        assertEquals(List.of(480, 240, 0), approveLeave(6, 8));
        assertEquals(List.of(0), approveLeave(1, 1));
    }

    @Test
    void creditsWholeRequestsWithinACountLimit() {
        publish(new WorkflowRule("LEVEL", null, null, 1));
        jdbc.update("""
                insert into form_policy(form_id, limit_value, limit_unit, limit_period)
                values (?, 1, 'COUNT', 'PER_MONTH')
                """, leave);
        assertEquals(List.of(480, 480), approveLeave(1, 2));
        assertEquals(List.of(0), approveLeave(6, 6));
    }

    @Test
    void creditsAllLeaveWithoutALimit() {
        publish(new WorkflowRule("LEVEL", null, null, 1));
        assertEquals(List.of(480, 480), approveLeave(1, 2));
    }

    @Test
    void overLimitWarningDoesNotPreventSubmission(@Autowired RequestLimitService limits) {
        publish(new WorkflowRule("LEVEL", null, null, 1));
        jdbc.update("""
                insert into form_policy(form_id, limit_value, limit_unit, limit_period)
                values (?, 1, 'DAY', 'PER_MONTH')
                """, leave);
        var first = draft();
        var next = new RequestPreviewRequest(leave, first.startAt().plusDays(1), first.endAt().plusDays(1),
                null, null);
        var check = new RequestLimitQuery(leave, next.startAt(), next.endAt(), null, null);
        assertFalse(limits.getLimit(employee, check).exceeded());
        requestService.create(employee, createRequest(first, manager), null);
        var warning = limits.getLimit(employee, check);
        assertTrue(warning.exceeded());
        assertEquals(0, BigDecimal.ONE.compareTo(warning.used()));
        assertEquals(0, BigDecimal.ONE.compareTo(warning.requested()));
        assertFalse(limits.getLimit(employee, new RequestLimitQuery(leave,
                first.startAt().plusMonths(1), first.endAt().plusMonths(1), null, null)).exceeded());
        requestService.decide(manager, requestService.getPendingApprovals(manager).getFirst().id(), true);
        assertTrue(limits.getLimit(employee, check).exceeded());
        assertNotNull(requestService.create(employee, createRequest(next, manager), null));
        requestService.decide(manager, requestService.getPendingApprovals(manager).getFirst().id(), false);
        assertEquals(0, BigDecimal.ONE.compareTo(limits.getLimit(employee, check).used()));
    }

    @Test
    void prefixesOnlyTheDefaultWorkflowName() {
        assertEquals("Quy trình Leave " + employee, workflows.get(director, leave).name());
        publish(new WorkflowRule("LEVEL", null, null, 1));
        assertEquals("Test", workflows.get(director, leave).name());
    }

    @Test
    void limitsTheSuggestedWorkflowNameToTheInputLength() {
        jdbc.update("UPDATE form SET name = ? WHERE id = ?", "A".repeat(255), leave);
        assertEquals("Quy trình " + "A".repeat(245), workflows.get(director, leave).name());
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
        var type = forms.list("").stream().filter(t -> t.id().equals(leave)).findFirst().orElseThrow();
        assertEquals("LEAVE", type.type());
        assertFalse(type.configured());
        assertThrows(NoMatchingWorkflowRuleException.class, () -> requestService.preview(employee, draft()));
    }

    @Test
    void comparesLeaveDaysAsTwentyFourHoursEach() {
        publish(new WorkflowRule("DURATION", ">=", BigDecimal.valueOf(72), 2),
                new WorkflowRule("LEVEL", null, null, 1));
        var twoDays = new RequestPreviewRequest(leave, draft().startAt(), draft().endAt().plusDays(1), null, null);
        var threeDays = new RequestPreviewRequest(leave, draft().startAt(), draft().endAt().plusDays(2), null, null);
        assertEquals(1, requestService.preview(employee, twoDays).approvalLevel());
        var preview = requestService.preview(employee, threeDays);
        assertEquals(0, BigDecimal.valueOf(72).compareTo(preview.hours()));
        assertEquals(2, preview.approvalLevel());
        assertNotNull(requestService.create(employee, createRequest(threeDays, director), null));
    }

    @Test
    void firstMatchUsesElapsedHoursAndAssignsOneChosenApprover() {
        publish(new WorkflowRule("DURATION", ">", BigDecimal.valueOf(24), 1),
                new WorkflowRule("DURATION", ">=", BigDecimal.valueOf(24), 2),
                new WorkflowRule("COUNT", "=", BigDecimal.ONE, 1),
                new WorkflowRule("LEVEL", null, null, 1));
        var preview = requestService.preview(employee, draft());
        assertEquals(0, BigDecimal.valueOf(24).compareTo(preview.hours()));
        assertEquals(2, preview.approvalLevel());
        assertTrue(preview.approvers().stream().anyMatch(a -> a.id().equals(director)));
        UUID request = requestService.create(employee, createRequest(draft(), director), null);
        assertEquals(1, jdbc.queryForObject("select count(*) from request_approvals where request_id = ?", Integer.class, request));
        publish(new WorkflowRule("LEVEL", null, null, 1));
        assertTrue(requestService.getPendingApprovals(manager).isEmpty());
        requestService.decide(director, requestService.getPendingApprovals(director).getFirst().id(), true);
        assertTrue(requestService.getPendingApprovals(director).isEmpty());
        assertEquals("APPROVED", jdbc.queryForObject("select status from requests where id = ? and closed_at is not null", String.class, request));
    }

    @Test
    void rejectsWrongLevelAfterWorkflowChange() {
        publish(new WorkflowRule("LEVEL", null, null, 1));
        assertEquals(1, requestService.preview(employee, draft()).approvalLevel());
        publish(new WorkflowRule("LEVEL", null, null, 2));
        assertThrows(InvalidApproverException.class, () -> requestService.create(employee, createRequest(draft(), manager), null));
        assertEquals(0, jdbc.queryForObject("select count(*) from requests where user_id = ?", Integer.class, employee));
    }

    @Test
    void cannotSelectSelf() {
        publish(new WorkflowRule("LEVEL", null, null, 1));
        assertThrows(InvalidApproverException.class, () -> requestService.create(manager, createRequest(draft(), manager), null));
    }

    @Test
    void rejectsStaleWorkflowAndInvalidRuleOrder() {
        var level = new WorkflowRule("LEVEL", null, null, 1);
        var count = new WorkflowRule("COUNT", ">", BigDecimal.ONE, 2);
        assertThrows(WorkflowConflictException.class, () -> workflows.save(director, leave,
                new UpdateWorkflowRequest(UUID.randomUUID(), "Test", List.of(level))));
        assertThrows(InvalidWorkflowException.class, () -> workflows.save(director, leave,
                new UpdateWorkflowRequest(null, "Test", List.of(level, count))));
    }

    @Test
    void rejectsOverlappingRequest() {
        publish(new WorkflowRule("LEVEL", null, null, 1));
        requestService.create(employee, createRequest(draft(), manager), null);
        assertThrows(RequestScheduleConflictException.class, () -> requestService.preview(employee, draft()));
    }

    @Test
    void unmatchedRulesBlockSubmission() {
        publish(new WorkflowRule("DURATION", ">", BigDecimal.valueOf(24), 2));
        assertThrows(NoMatchingWorkflowRuleException.class, () -> requestService.create(employee, createRequest(draft(), manager), null));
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
        requestService.create(employee, createRequest(draft(), other), null);
        assertTrue(requestService.getPendingApprovals(manager).isEmpty());
        UUID request = requestService.getPendingApprovals(other).getFirst().id();
        assertThrows(PendingApprovalNotFoundException.class, () -> requestService.decide(manager, request, true));
    }

    @Test
    void exemptDirectorDoesNotSubmit() {
        assertThrows(AccessDeniedException.class, () -> requestService.preview(director, draft()));
    }

    @Test
    void countIncludesCurrentRequestAndRejectionIsFinal() {
        publish(new WorkflowRule("COUNT", "=", BigDecimal.ONE, 2), new WorkflowRule("LEVEL", null, null, 1));
        UUID id = requestService.create(employee, createRequest(draft(), director), null);
        requestService.decide(director, requestService.getPendingApprovals(director).getFirst().id(), false);
        assertEquals("REJECTED", jdbc.queryForObject("select status from requests where id = ?", String.class, id));
        assertTrue(requestService.getPendingApprovals(manager).isEmpty());
    }

    @Test
    void apiAcceptsOnlyTheEmployeeSelection(@Autowired WebApplicationContext context, @Autowired TokenService tokens)
            throws Exception {
        publish(new WorkflowRule("LEVEL", null, null, 1));
        var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        var token = "Bearer " + tokens.generateToken(employee, "EMPLOYEE");
        mvc.perform(get("/api/v1/requests/limit").header("Authorization", token)
                        .param("formId", leave.toString())
                        .param("startAt", "2040-02-01T08:00:00+07:00")
                        .param("endAt", "2040-02-01T17:00:00+07:00"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.exceeded").value(false));
        mvc.perform(post("/api/v1/requests/limit").header("Authorization", token))
                .andExpect(status().isMethodNotAllowed());
        String draft = """
                {"formId":"%s","startAt":"2040-02-01T08:00:00+07:00",
                 "endAt":"2040-02-01T17:00:00+07:00"}
                """.formatted(leave);
        mvc.perform(post("/api/v1/requests/preview").header("Authorization", token)
                        .contentType("application/json").content(draft.replace(leave.toString(), UUID.randomUUID().toString())))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("INVALID_FORM"));
        mvc.perform(post("/api/v1/requests/preview").header("Authorization", token)
                        .contentType("application/json").content(draft))
                .andExpect(status().isOk()).andExpect(jsonPath("$.approvalLevel").value(1));
        var request = new MockMultipartFile("request", "request.json", "application/json", """
                {"formId":"%s","startAt":"2040-02-01T08:00:00+07:00",
                 "endAt":"2040-02-01T17:00:00+07:00","approverId":"%s"}
                """.formatted(leave, manager).getBytes(StandardCharsets.UTF_8));
        mvc.perform(multipart("/api/v1/requests").file(request).header("Authorization", token))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/v1/requests/approvals").header("Authorization", "Bearer " + tokens.generateToken(manager, "MANAGER")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].type").value("LEAVE"));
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
        jdbc.execute(new ClassPathResource("db/migration/V13__simplify_form.sql").getContentAsString(StandardCharsets.UTF_8));
        assertEquals(manager, jdbc.queryForObject("select approver_id from request_approvals where request_id = ?", UUID.class, id));
        assertEquals("Annual", jdbc.queryForObject("""
                select t.name from form t join requests r on t.id = r.form_id where r.id = ?
                """, String.class, id));
        assertEquals(0, jdbc.queryForObject("select count(*) from approval_workflows where is_active", Integer.class));
    }
}
