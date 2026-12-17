package me.giangnguyen.attendancetracker.schedule;

import me.giangnguyen.attendancetracker.request.RequestService;
import me.giangnguyen.attendancetracker.project.Project;
import me.giangnguyen.attendancetracker.project.Shift;
import me.giangnguyen.attendancetracker.request.Request;
import me.giangnguyen.attendancetracker.request.RequestType;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class WorkScheduleTests {
    @ParameterizedTest
    @ValueSource(strings = {"FIELD", "BUSINESS_TRIP", "LEAVE", "OVERTIME"})
    void resolvesShiftFromRequestOnlyWhenRequired(String code) {
        RequestType type = new RequestType();
        type.setCode(code);
        Request request = new Request();
        RequestService service = new RequestService();
        WorkSchedule schedule = new WorkSchedule();
        schedule.setRequest(request);

        boolean requiresShift = code.equals("FIELD") || code.equals("BUSINESS_TRIP");
        Project project = null;
        Shift shift = null;
        if (!code.equals("LEAVE")) {
            project = new Project();
            project.setWorkMode(requiresShift ? code : "OFFICE");
        }
        if (requiresShift) {
            shift = new Shift();
            shift.setProject(project);
        }

        service.assignReferences(request, type, project, shift);
        assertSame(type, request.getRequestType());
        assertSame(project, request.getProject());
        assertEquals(code, request.getRequestTypeCode());
        if (requiresShift) {
            assertEquals(code, request.getProjectWorkMode());
            assertSame(request.getProject(), schedule.getRequest().getShift().getProject());
        } else {
            assertNull(schedule.getRequest().getShift());
            assertEquals(code.equals("OVERTIME") ? "OFFICE" : null, request.getProjectWorkMode());
        }
    }
}
