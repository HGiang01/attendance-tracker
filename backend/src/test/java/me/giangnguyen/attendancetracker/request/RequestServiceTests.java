package me.giangnguyen.attendancetracker.request;

import me.giangnguyen.attendancetracker.form.type.FormType;
import me.giangnguyen.attendancetracker.form.Form;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import me.giangnguyen.attendancetracker.project.Project;
import me.giangnguyen.attendancetracker.project.shift.Shift;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class RequestServiceTests {
    @InjectMocks RequestService service;

    @ParameterizedTest
    @ValueSource(strings = {"FIELD", "BUSINESS_TRIP", "LEAVE", "OVERTIME"})
    void resolvesShiftFromRequestOnlyWhenRequired(String code) {
        Form type = new Form();
        type.setType(FormType.valueOf(code));
        Request request = new Request();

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
        assertEquals(code, request.getForm().getType().name());
        if (requiresShift) {
            assertSame(request.getProject(), request.getShift().getProject());
        } else {
            assertNull(request.getShift());
        }
    }
}
