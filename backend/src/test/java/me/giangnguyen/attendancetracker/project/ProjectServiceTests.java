package me.giangnguyen.attendancetracker.project;

import jakarta.persistence.EntityManager;
import me.giangnguyen.attendancetracker.project.dto.ProjectRequest;
import me.giangnguyen.attendancetracker.project.dto.ShiftRequest;
import me.giangnguyen.attendancetracker.user.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;

@SpringBootTest
@Transactional
class ProjectServiceTests {
    @Autowired ProjectService service;
    @Autowired EntityManager entityManager;
    @MockitoBean UserService users;

    @Test
    @WithMockUser(roles = "MANAGER")
    void persistsUpdatesAndRemovesBothRows() {
        UUID manager = UUID.randomUUID();
        String name = "Test " + UUID.randomUUID();
        LocalDate date = LocalDate.of(2026, 12, 1);
        var shift = new ShiftRequest(name, "OFFICE", LocalTime.of(8, 0), LocalTime.of(17, 0), null, null);
        var created = service.create(manager, new ProjectRequest(name, "Office", date, null, shift));
        verify(users).getActiveUser(manager);
        entityManager.flush();
        entityManager.clear();
        assertEquals(created, service.get(created.id()));
        assertTrue(service.list().contains(created));

        var changed = new ShiftRequest(name, "FIELD", LocalTime.of(9, 0), LocalTime.of(18, 0),
                LocalTime.NOON, LocalTime.of(13, 0));
        var updated = service.update(created.id(), new ProjectRequest(name, "Site", date, date, changed));
        entityManager.flush();
        entityManager.createNativeQuery("SET CONSTRAINTS projects_shift_mode_fkey IMMEDIATE").executeUpdate();
        entityManager.clear();
        assertEquals(created.shift().id(), updated.shift().id());
        assertEquals(updated, service.get(created.id()));
        assertEquals("FIELD", entityManager.find(Project.class, created.id()).getWorkMode());

        service.delete(created.id());
        entityManager.flush();
        entityManager.clear();
        assertNull(entityManager.find(Project.class, created.id()));
        assertNull(entityManager.find(Shift.class, created.shift().id()));
    }
}
