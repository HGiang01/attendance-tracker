package me.giangnguyen.attendancetracker.attendance;

import java.math.BigDecimal;

import me.giangnguyen.attendancetracker.attendance.dto.AttendanceRequest;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AttendanceControllerTest {
    private final AttendanceService service = mock(AttendanceService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new AttendanceController(service)).build();

    @Test
    void bindsCoordinatesWithAndWithoutPhoto() throws Exception {
        var file = new MockMultipartFile("file", new byte[]{1});
        var point = new AttendanceRequest(BigDecimal.TEN, BigDecimal.ONE);
        mvc.perform(multipart("/api/v1/attendance/me").file(file).param("latitude", "10").param("longitude", "1"))
                .andExpect(status().isOk());
        verify(service).recordAttendance(null, point, file);

        mvc.perform(multipart("/api/v1/attendance/me").param("latitude", "10").param("longitude", "1"))
                .andExpect(status().isOk());
        verify(service).recordAttendance(null, point, null);
    }
}
