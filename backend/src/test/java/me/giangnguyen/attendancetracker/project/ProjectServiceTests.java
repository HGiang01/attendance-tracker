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
import java.util.List;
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
    void sharesShiftsAndRemovesOnlyProjectLinks() {
        UUID manager = UUID.randomUUID();
        String name = "Test " + UUID.randomUUID();
        LocalDate date = LocalDate.of(2026, 12, 1);
        var shift = new ShiftRequest(name, "OFFICE", LocalTime.of(8, 0), LocalTime.of(17, 0), null, null);
        var created = service.create(manager, new ProjectRequest(name, "Office", date, null, shift, List.of()));
        verify(users).getActiveUser(manager);
        entityManager.flush();
        entityManager.clear();
        var key = new ProjectShiftId(created.id(), created.shifts().getFirst().id());
        assertNotNull(entityManager.find(ProjectShift.class, key));
        assertEquals(created, service.get(created.id()));
        assertTrue(service.list().contains(created));

        UUID sharedId = created.shifts().getFirst().id();
        var evening = new ShiftRequest(name + " PM", "OFFICE", LocalTime.of(17, 0), LocalTime.of(21, 0), null, null);
        var second = service.create(manager, new ProjectRequest(name + " B", "Office", date, null,
                evening, List.of(sharedId)));
        entityManager.flush();
        entityManager.clear();
        assertEquals(2, second.shifts().size());
        assertEquals(second, service.get(second.id()));
        assertEquals(created, service.get(created.id()));

        var updated = service.update(second.id(), new ProjectRequest(name + " B", "Site", date, null,
                null, List.of(sharedId)));
        entityManager.flush();
        entityManager.clear();
        assertEquals(created.shifts(), updated.shifts());
        assertEquals(updated, service.get(second.id()));

        service.delete(created.id());
        entityManager.flush();
        entityManager.clear();
        assertNull(entityManager.find(Project.class, created.id()));
        assertNull(entityManager.find(ProjectShift.class, key));
        assertNotNull(entityManager.find(Shift.class, sharedId));
        assertEquals(updated, service.get(second.id()));
    }
}
