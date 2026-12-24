package me.giangnguyen.attendancetracker.request;

import me.giangnguyen.attendancetracker.auth.token.TokenService;
import me.giangnguyen.attendancetracker.common.util.ImageStorageUtil;
import me.giangnguyen.attendancetracker.support.RequestTestUsers;
import me.giangnguyen.attendancetracker.workflow.WorkflowService;
import me.giangnguyen.attendancetracker.workflow.dto.UpdateWorkflowRequest;
import me.giangnguyen.attendancetracker.workflow.dto.WorkflowRule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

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
    private UUID formId;
    private String payload;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context, @Autowired TokenService tokens,
               @Autowired WorkflowService workflowService) {
        setupUsers();
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        employeeToken = "Bearer " + tokens.generateToken(employee, "EMPLOYEE");
        managerToken = "Bearer " + tokens.generateToken(manager, "MANAGER");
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
    void createsAdjustmentWithoutEvidence() throws Exception {
        mvc.perform(post(URL).header("Authorization", employeeToken).contentType("application/json").content(payload))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/v1/approvals").header("Authorization", managerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].evidenceUrls").isEmpty());
        verifyNoInteractions(imageStorageUtil);
    }

    @Test
    void exposesOnlyASignedAttachmentLinkToTheApprover() throws Exception {
        when(imageStorageUtil.uploadRequestAttachment(any())).thenReturn("requests/proof.pdf");
        when(imageStorageUtil.getUrl("requests/proof.pdf")).thenReturn("https://example.test/signed");
        var request = new MockMultipartFile("request", "request.json", "application/json",
                payload.getBytes(StandardCharsets.UTF_8));
        var file = new MockMultipartFile("file", "proof.pdf", "application/pdf", "%PDF-1.7".getBytes(StandardCharsets.US_ASCII));
        mvc.perform(multipart(URL).file(request).file(file).header("Authorization", employeeToken))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/v1/approvals").header("Authorization", managerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].evidenceUrls[0]").value("https://example.test/signed"));
    }

    @Test
    void rejectsOversizeAttachmentBeforeStorage() throws Exception {
        var request = new MockMultipartFile("request", "request.json", "application/json",
                payload.getBytes(StandardCharsets.UTF_8));
        var file = new MockMultipartFile("file", "proof.png", "image/png", new byte[5 * 1024 * 1024 + 1]);
        mvc.perform(multipart(URL).file(request).file(file).header("Authorization", employeeToken))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(imageStorageUtil);
    }
}
