package me.giangnguyen.attendancetracker.request;

import me.giangnguyen.attendancetracker.auth.token.TokenService;
import me.giangnguyen.attendancetracker.common.util.ImageStorageUtil;
import me.giangnguyen.attendancetracker.support.RequestTestUsers;
import me.giangnguyen.attendancetracker.workflow.WorkflowService;
import me.giangnguyen.attendancetracker.workflow.dto.UpdateWorkflowRequest;
import me.giangnguyen.attendancetracker.workflow.dto.WorkflowRule;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.TestSecurityContextHolder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Transactional
@WithMockUser(roles = "MANAGER")
class RequestControllerTests extends RequestTestUsers {
    private static final String URL = "/api/v1/requests";
    @MockitoBean ImageStorageUtil imageStorageUtil;
    private MockMvc mvc;
    private String employeeToken;
    private String managerToken;
    private String directorToken;
    @Autowired WorkflowService workflowService;
    @Autowired EntityManager entityManager;
    private UUID formId;
    private String payload;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context, @Autowired TokenService tokens) {
        setupUsers();
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        employeeToken = "Bearer " + tokens.generateToken(employee, "EMPLOYEE");
        managerToken = "Bearer " + tokens.generateToken(manager, "MANAGER");
        directorToken = "Bearer " + tokens.generateToken(director, "MANAGER");
        formId = jdbc.queryForObject("INSERT INTO form(type,name) VALUES ('ATTENDANCE_ADJUSTMENT',?) RETURNING id",
                UUID.class, "Adjustment " + employee);
        workflowService.save(director, formId, new UpdateWorkflowRequest(null, "Adjustment",
                List.of(new WorkflowRule("LEVEL", null, null, 1))));
        payload = """
                {"formId":"%s","startAt":"2040-02-01T08:00:00+07:00",
                 "endAt":"2040-02-01T17:00:00+07:00","approverId":"%s"}
                """.formatted(formId, manager);
    }

    @Test
    void readsLimitsBeforeDatesAreEntered() throws Exception {
        mvc.perform(get(URL + "/limit").header("Authorization", employeeToken)
                        .param("formId", formId.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.exceeded").value(false));
        mvc.perform(get(URL + "/limit").header("Authorization", employeeToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createsAdjustmentWithoutAttachment() throws Exception {
        var request = new MockMultipartFile("request", "request.json", "application/json",
                payload.getBytes(StandardCharsets.UTF_8));
        mvc.perform(multipart(URL).file(request).header("Authorization", employeeToken))
                .andExpect(status().isCreated());
        mvc.perform(get(URL + "/approvals").header("Authorization", managerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].attachmentUrls").isEmpty());
        verify(imageStorageUtil, never()).uploadRequestAttachment(any(), any());
    }

    @Test
    void exposesOnlyASignedAttachmentLinkToTheApprover() throws Exception {
        when(imageStorageUtil.uploadRequestAttachment(any(), any())).thenReturn("requests/proof.pdf");
        when(imageStorageUtil.getRequestAttachmentUrls(List.of("requests/proof.pdf")))
                .thenReturn(List.of("https://example.test/signed"));
        var request = new MockMultipartFile("request", "request.json", "application/json",
                payload.getBytes(StandardCharsets.UTF_8));
        var file = new MockMultipartFile("file", "proof.pdf", "application/pdf", "%PDF-1.7".getBytes(StandardCharsets.US_ASCII));
        mvc.perform(multipart(URL).file(request).file(file).header("Authorization", employeeToken))
                .andExpect(status().isCreated());
        mvc.perform(get(URL + "/approvals").header("Authorization", managerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].attachmentUrls[0]").value("https://example.test/signed"));
    }

    @Test
    void listsOwnRequestsAndDeletesOnlyPendingOnes() throws Exception {
        when(imageStorageUtil.uploadRequestAttachment(any(), any())).thenReturn("requests/proof.pdf");
        var request = new MockMultipartFile("request", "request.json", "application/json",
                payload.getBytes(StandardCharsets.UTF_8));
        var file = new MockMultipartFile("file", "proof.pdf", "application/pdf", "%PDF-1.7".getBytes(StandardCharsets.US_ASCII));
        String pending = createRequest(request, file);
        String approved = createRequest(request, file);
        mvc.perform(patch(URL + "/" + approved + "/approve").header("Authorization", managerToken))
                .andExpect(status().isOk());

        mvc.perform(get(URL).header("Authorization", employeeToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.id == '" + pending + "')].status").value("PENDING"))
                .andExpect(jsonPath("$[?(@.id == '" + approved + "')].status").value("APPROVED"))
                .andExpect(jsonPath("$[0].approvals[0].approver").value("Test"));
        mvc.perform(get(URL).header("Authorization", managerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());

        mvc.perform(delete(URL + "/" + pending).header("Authorization", managerToken))
                .andExpect(status().isNotFound());
        mvc.perform(delete(URL + "/" + approved).header("Authorization", employeeToken))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.errorCode").value("PENDING_REQUEST_NOT_FOUND"));
        verify(imageStorageUtil, never()).deleteImageAfterCommit(any());

        mvc.perform(delete(URL + "/" + pending).header("Authorization", employeeToken))
                .andExpect(status().isNoContent());
        verify(imageStorageUtil).deleteImageAfterCommit("requests/proof.pdf");
        mvc.perform(get(URL).header("Authorization", employeeToken))
                .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].id").value(approved));
    }

    @Test
    void waitsForEveryApproverBeforeUpdatingTheSchedule() throws Exception {
        UUID leave = jdbc.queryForObject("INSERT INTO form(type,name) VALUES ('FIELD',?) RETURNING id",
                UUID.class, "Field " + employee);
        workflowService.save(director, leave, new UpdateWorkflowRequest(null, "Field",
                List.of(new WorkflowRule("COUNT", ">", BigDecimal.valueOf(99), 2), new WorkflowRule("LEVEL", null, null, 1))));
        String details = jdbc.queryForObject("""
                SELECT '{"formId":"' || ? || '","startAt":"2040-02-01T08:00:00+07:00","endAt":"2040-02-02T17:00:00+07:00","projectId":"'
                    || default_project_id || '","shiftId":"' || default_shift_id || '","approverId":"' || ? || '"}'
                FROM users WHERE id = ?
                """, String.class, leave.toString(), manager.toString(), employee);
        jdbc.update("UPDATE shifts SET working_days = '{1,2,3,4,5,6,7}' WHERE id = (SELECT default_shift_id FROM users WHERE id = ?)", employee);
        // The employee already has an untouched office day.
        jdbc.update("""
                WITH day AS (INSERT INTO work_days(user_id, work_date, project_id, shift_id)
                    SELECT id, '2040-02-01', default_project_id, default_shift_id FROM users WHERE id = ? RETURNING id)
                INSERT INTO work_schedules(work_day_id, work_mode, event_type, scheduled_time)
                SELECT id, 'FIELD', 'CHECK_IN', timestamptz '2040-02-01 08:00+07' FROM day
                """, employee);
        String request = createRequest(new MockMultipartFile("request", "request.json", "application/json",
                details.getBytes(StandardCharsets.UTF_8)), new MockMultipartFile("file", new byte[0]));
        jdbc.update("""
                INSERT INTO request_approvals(request_id, step_id, approver_id)
                SELECT ?, s.id, ? FROM approval_steps s JOIN approval_workflows w ON w.id = s.workflow_id
                WHERE w.form_id = ? AND s.step_order = 1
                """, UUID.fromString(request), director, leave);
        entityManager.clear();

        mvc.perform(get(URL).header("Authorization", employeeToken))
                .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].approvals.length()").value(2));
        mvc.perform(get(URL + "/approvals").header("Authorization", directorToken)).andExpect(jsonPath("$").isEmpty());
        mvc.perform(patch(URL + "/" + request + "/approve").header("Authorization", directorToken))
                .andExpect(status().isNotFound());
        mvc.perform(patch(URL + "/" + request + "/approve").header("Authorization", managerToken))
                .andExpect(status().isOk());
        mvc.perform(get(URL).header("Authorization", employeeToken))
                .andExpect(jsonPath("$[0].status").value("PENDING"));
        assertEquals(0, countFieldSlots("2040-02-02"));
        mvc.perform(get(URL + "/approvals").header("Authorization", managerToken)).andExpect(jsonPath("$").isEmpty());
        mvc.perform(get(URL + "/approvals").header("Authorization", directorToken))
                .andExpect(jsonPath("$[0].approvals[0].status").value("APPROVED"))
                .andExpect(jsonPath("$[0].approvals[1].level").value(2));

        mvc.perform(patch(URL + "/" + request + "/approve").header("Authorization", directorToken))
                .andExpect(status().isOk());
        mvc.perform(get(URL).header("Authorization", employeeToken))
                .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].status").value("APPROVED"));
        assertEquals(4, countFieldSlots("2040-02-01"));
        assertEquals(4, countFieldSlots("2040-02-02"));
    }

    @Test
    void approvesOvertimeOnDayOffUnderItsProjectAndRejectsShiftOverlap() throws Exception {
        jdbc.update("UPDATE form SET type = 'OVERTIME' WHERE id = ?", formId);
        jdbc.update("UPDATE shifts SET working_days = '{1,2,3,4,5}' WHERE id = (SELECT default_shift_id FROM users WHERE id = ?)", employee);
        entityManager.clear();
        UUID project = jdbc.queryForObject("""
                INSERT INTO projects(name, location, start_date) VALUES (?, 'Site', '2040-01-01') RETURNING id
                """, UUID.class, "Overtime " + employee);
        jdbc.update("""
                INSERT INTO shifts(project_id, name, start_time, end_time) VALUES (?, 'Night', '20:00', '23:00')
                """, project);
        String details = payload.replace("\"approverId\"", "\"projectId\":\"" + project + "\",\"approverId\"");
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(URL + "/preview")
                        .contentType("application/json").content(details).header("Authorization", employeeToken))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("OVERTIME_DURING_SHIFT"));

        // 2040-02-05 is a Sunday.
        String request = createRequest(new MockMultipartFile("request", "request.json", "application/json",
                details.replace("2040-02-01", "2040-02-05").getBytes(StandardCharsets.UTF_8)), new MockMultipartFile("file", new byte[0]));
        mvc.perform(patch(URL + "/" + request + "/approve").header("Authorization", managerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.unchangedDates").isEmpty());
        entityManager.flush();
        assertEquals(project, jdbc.queryForObject("SELECT project_id FROM work_days WHERE user_id = ?", UUID.class, employee));
    }

    @Test
    void creditsLateArrivalToTheWorkDayOnly() throws Exception {
        jdbc.update("UPDATE form SET type = 'LATE_EARLY' WHERE id = ?", formId);
        jdbc.update("""
                UPDATE shifts SET working_days = '{1,2,3,4,5,6,7}', start_time = '08:00', end_time = '17:00'
                WHERE id = (SELECT default_shift_id FROM users WHERE id = ?)
                """, employee);
        entityManager.clear();
        String request = createRequest(new MockMultipartFile("request", "request.json", "application/json",
                payload.replace("17:00:00", "09:00:00").getBytes(StandardCharsets.UTF_8)), new MockMultipartFile("file", new byte[0]));
        mvc.perform(patch(URL + "/" + request + "/approve").header("Authorization", managerToken))
                .andExpect(status().isOk());
        entityManager.flush();
        assertEquals(60, jdbc.queryForObject(
                "SELECT worked_minutes FROM work_days WHERE user_id = ? AND work_date = '2040-02-01'", Integer.class, employee));
        assertEquals("08:00", jdbc.queryForObject("""
                SELECT to_char(min(s.scheduled_time) AT TIME ZONE 'Asia/Ho_Chi_Minh', 'HH24:MI')
                FROM work_schedules s JOIN work_days d ON d.id = s.work_day_id WHERE d.user_id = ? AND s.status = 'WAITING'
                """, String.class, employee));
    }

    @Test
    void allowsOneLateOrEarlyRequestPerDayUnlessRejected() throws Exception {
        jdbc.update("UPDATE form SET type = 'LATE_EARLY' WHERE id = ?", formId);
        entityManager.clear();
        var file = new MockMultipartFile("file", new byte[0]);
        String late = payload.replace("17:00:00", "09:00:00");
        String early = payload.replace("08:00:00", "16:00:00");
        String request = createRequest(requestPart(late), file);
        mvc.perform(multipart(URL).file(requestPart(early)).file(file).header("Authorization", employeeToken))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("REQUEST_SCHEDULE_CONFLICT"));
        createRequest(requestPart(early.replace("2040-02-01", "2040-02-02")), file);

        mvc.perform(patch(URL + "/" + request + "/reject").header("Authorization", managerToken))
                .andExpect(status().isNoContent());
        createRequest(requestPart(early), file);
    }

    @Test
    void approvesWholeDaysOfLeaveAndLeavesTheNextDayFree() throws Exception {
        jdbc.update("UPDATE form SET type = 'LEAVE' WHERE id = ?", formId);
        jdbc.update("UPDATE shifts SET working_days = '{1,2,3,4,5,6,7}' WHERE id = (SELECT default_shift_id FROM users WHERE id = ?)", employee);
        entityManager.clear();
        var file = new MockMultipartFile("file", new byte[0]);
        // The time of day must not matter, even on the last day.
        String request = createRequest(requestPart(payload.replace("2040-02-01T17:00:00", "2040-02-03T09:00:00")), file);
        mvc.perform(multipart(URL).file(requestPart(payload.replace("2040-02-01", "2040-02-03"))).file(file)
                        .header("Authorization", employeeToken))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("REQUEST_SCHEDULE_CONFLICT"));
        createRequest(requestPart(payload.replace("2040-02-01", "2040-02-04")), file);

        mvc.perform(patch(URL + "/" + request + "/approve").header("Authorization", managerToken))
                .andExpect(status().isOk());
        entityManager.flush();
        assertEquals(List.of("2040-02-01 LEAVE 480", "2040-02-02 LEAVE 480", "2040-02-03 LEAVE 480"), jdbc.queryForList("""
                SELECT work_date || ' ' || status || ' ' || worked_minutes FROM work_days WHERE user_id = ? ORDER BY work_date
                """, String.class, employee));
    }

    private MockMultipartFile requestPart(String details) {
        return new MockMultipartFile("request", "request.json", "application/json", details.getBytes(StandardCharsets.UTF_8));
    }

    private int countFieldSlots(String date) {
        return jdbc.queryForObject("""
                SELECT count(*) FROM work_schedules s JOIN work_days d ON d.id = s.work_day_id
                WHERE d.user_id = ? AND d.work_date = CAST(? AS date) AND s.work_mode = 'FIELD' AND s.status = 'WAITING'
                """, Integer.class, employee, date);
    }

    @Test
    void allowsOnlyManagersToReadApprovals() throws Exception {
        // Spring Security adds the mock manager authorities to the token unless the context is cleared.
        TestSecurityContextHolder.clearContext();
        mvc.perform(get(URL + "/approvals").header("Authorization", employeeToken)).andExpect(status().isForbidden());
    }

    private String createRequest(MockMultipartFile request, MockMultipartFile file) throws Exception {
        return mvc.perform(multipart(URL).file(request).file(file).header("Authorization", employeeToken))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString().replace("\"", "");
    }
}
