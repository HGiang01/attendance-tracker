package me.giangnguyen.attendancetracker.attendance;

import me.giangnguyen.attendancetracker.attendance.exception.InvalidWorkScheduleException;
import me.giangnguyen.attendancetracker.project.Project;
import me.giangnguyen.attendancetracker.project.Shift;
import me.giangnguyen.attendancetracker.request.Request;
import me.giangnguyen.attendancetracker.schedule.WorkSchedule;
import me.giangnguyen.attendancetracker.schedule.WorkScheduleRepository;
import me.giangnguyen.attendancetracker.user.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AttendanceServiceTests {
    private final WorkDayRepository days = mock(WorkDayRepository.class);
    private final WorkScheduleRepository schedules = mock(WorkScheduleRepository.class);
    private final AttendanceService service = new AttendanceService(days, schedules);
    private final LocalDate date = LocalDate.of(2026, 12, 1);
    private final User user = new User();

    private Request approvedSchedule(String type) {
        user.setId(UUID.randomUUID());
        user.setDefaultWorkMode("OFFICE");
        Request request = new Request();
        request.setRequestTypeCode(type);
        WorkSchedule schedule = new WorkSchedule();
        schedule.setRequest(request);
        when(schedules.findByUserIdAndWorkDateAndRequestStatus(user.getId(), date, "APPROVED"))
                .thenReturn(Optional.of(schedule));
        return request;
    }

    @ParameterizedTest
    @ValueSource(strings = {"FIELD", "BUSINESS_TRIP"})
    void usesApprovedAssignment(String type) {
        Request request = approvedSchedule(type);
        request.setProject(new Project());
        request.setShift(new Shift());
        when(days.save(any())).thenAnswer(call -> call.getArgument(0));

        WorkDay day = service.getOrCreateWorkDay(user, date);
        assertEquals(type, day.getWorkMode());
        assertSame(request.getProject(), day.getProject());
        assertSame(request.getShift(), day.getShift());
    }

    @Test
    void leaveDoesNotFallBackToDefaultShift() {
        approvedSchedule("LEAVE");
        assertThrows(InvalidWorkScheduleException.class, () -> service.getOrCreateWorkDay(user, date));
        verify(days, never()).save(any());
    }

    @Test
    void existingDayKeepsItsOriginalMode() {
        user.setId(UUID.randomUUID());
        user.setDefaultWorkMode("FIELD");
        WorkDay original = new WorkDay();
        original.setWorkMode("OFFICE");
        when(days.findByUserIdAndWorkDate(user.getId(), date)).thenReturn(Optional.of(original));

        assertEquals("OFFICE", service.getOrCreateWorkDay(user, date).getWorkMode());
        verifyNoInteractions(schedules);
        verify(days, never()).save(any());
    }
}
