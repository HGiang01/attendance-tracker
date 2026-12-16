package me.giangnguyen.attendancetracker.schedule;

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
        request.setRequestType(type);
        WorkSchedule schedule = new WorkSchedule();
        schedule.setRequest(request);

        boolean required = code.equals("FIELD") || code.equals("BUSINESS_TRIP");
        assertEquals(!required, request.isShiftValid());
        assertNull(schedule.getShift());

        Shift shift = new Shift();
        request.setShift(shift);
        assertEquals(required, request.isShiftValid());
        if (required) assertSame(shift, schedule.getShift());
    }
}
