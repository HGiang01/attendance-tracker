package me.giangnguyen.attendancetracker.project;

import me.giangnguyen.attendancetracker.attendance.AttendanceService;
import me.giangnguyen.attendancetracker.common.exception.GlobalExceptionHandler;
import me.giangnguyen.attendancetracker.user.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalTime;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ProjectControllerTests {
    private static final String URL = "/api/v1/projects";
    private static final String BODY = """
            {"name":"Project","location":"Office","startDate":"2026-12-01",
             "shift":{"name":"Morning","workMode":"OFFICE","startTime":"08:00","endTime":"17:00",
                      "breakStartTime":"12:00","breakEndTime":"13:00"}}
            """;
    private final ProjectRepository projects = mock(ProjectRepository.class);
    private final ShiftRepository shifts = mock(ShiftRepository.class);
    private final AttendanceService attendance = mock(AttendanceService.class);
    private final ProjectService service = new ProjectService(projects, shifts, mock(UserService.class), attendance);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new ProjectController(service))
            .setControllerAdvice(new GlobalExceptionHandler()).build();

    @Test
    void rejectsInvalidDatesModesAndBreaksBeforeSaving() throws Exception {
        for (String body : new String[]{
                BODY.replace("OFFICE", "FIELD"),
                BODY.replace("OFFICE", "UNKNOWN"),
                BODY.replace("17:00", "07:00"),
                BODY.replace("13:00", "18:00"),
                BODY.replace("\"12:00\"", "null"),
                BODY.replace("\"location\"", "\"endDate\":\"2026-11-30\",\"location\"")
        }) {
            mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(projects, shifts);
    }

    @Test
    void returnsNotFoundForMissingProject() throws Exception {
        mvc.perform(get(URL + "/{id}", UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("PROJECT_NOT_FOUND"));
    }

    @Test
    void allowsProjectEditsWithoutCheckingWorkDaysWhenScheduleIsUnchanged() throws Exception {
        UUID id = UUID.randomUUID();
        Project project = new Project();
        project.setId(id);
        Shift shift = new Shift();
        shift.setId(UUID.randomUUID());
        shift.setWorkMode("OFFICE");
        shift.setStartTime(LocalTime.of(8, 0));
        shift.setEndTime(LocalTime.of(17, 0));
        shift.setBreakStartTime(LocalTime.NOON);
        shift.setBreakEndTime(LocalTime.of(13, 0));
        shift.setName("Morning");
        project.getProjectShifts().add(new ProjectShift(project, shift));
        when(projects.findForUpdateById(id)).thenReturn(Optional.of(project));

        mvc.perform(put(URL + "/{id}", id).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Project"))
                .andExpect(jsonPath("$.shifts[0].name").value("Morning"));
        verifyNoInteractions(attendance);
    }

    @Test
    void protectsRecordedWorkDays() throws Exception {
        UUID id = UUID.randomUUID();
        Project project = new Project();
        project.setId(id);
        Shift shift = new Shift();
        shift.setId(UUID.randomUUID());
        shift.setWorkMode("OFFICE");
        shift.setStartTime(LocalTime.of(9, 0));
        shift.setName("Morning");
        project.getProjectShifts().add(new ProjectShift(project, shift));
        when(projects.findForUpdateById(id)).thenReturn(Optional.of(project));
        when(attendance.hasWorkDays(id, shift.getId())).thenReturn(true);

        mvc.perform(put(URL + "/{id}", id).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("SHIFT_IN_USE"));
    }
}
