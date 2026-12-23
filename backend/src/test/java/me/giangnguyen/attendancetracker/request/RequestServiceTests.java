package me.giangnguyen.attendancetracker.request;

import me.giangnguyen.attendancetracker.form.Form;
import static org.mockito.Mockito.mock;
import me.giangnguyen.attendancetracker.project.Project;
import me.giangnguyen.attendancetracker.project.Shift;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class RequestServiceTests {
    @ParameterizedTest
    @ValueSource(strings = {"FIELD", "BUSINESS_TRIP", "LEAVE", "OVERTIME"})
    void resolvesShiftFromRequestOnlyWhenRequired(String code) {
        Form type = new Form();
        type.setCode(code);
        Request request = new Request();
        RequestService service = new RequestService(mock(RequestRepository.class));

        boolean requiresShift = code.equals("FIELD") || code.equals("BUSINESS_TRIP");
        Project project = null;
        Shift shift = null;
        if (!code.equals("LEAVE")) {
            project = new Project();
        }
        if (requiresShift) {
            shift = new Shift();
            shift.setProject(project);
        }

        service.assignReferences(request, type, project, shift);
        assertSame(type, request.getForm());
        assertSame(project, request.getProject());
        assertEquals(code, request.getForm().getCode());
        if (requiresShift) {
            assertSame(request.getProject(), request.getShift().getProject());
        } else {
            assertNull(request.getShift());
        }
    }
}
