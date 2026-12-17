package me.giangnguyen.attendancetracker.project;

import jakarta.persistence.EntityManager;
import me.giangnguyen.attendancetracker.project.dto.CreateProjectRequest;
import me.giangnguyen.attendancetracker.project.dto.CreateShiftRequest;
import me.giangnguyen.attendancetracker.project.dto.UpdateProjectRequest;
import me.giangnguyen.attendancetracker.project.dto.UpdateShiftRequest;
import me.giangnguyen.attendancetracker.project.exception.InvalidShiftSelectionException;
import me.giangnguyen.attendancetracker.user.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.context.SecurityContextHolder;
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
@WithMockUser(roles = "MANAGER")
class ProjectServiceTests {
    @Autowired ProjectService service;
    @Autowired ShiftRepository shiftRepository;
    @Autowired EntityManager entityManager;
    @MockitoBean UserService users;

    private final UUID manager = UUID.randomUUID();
    private final CreateShiftRequest morning = new CreateShiftRequest("Morning", LocalTime.of(8, 0),
            LocalTime.of(17, 0), null, null);

    private CreateProjectRequest project(CreateShiftRequest... shifts) {
        return new CreateProjectRequest("Test " + UUID.randomUUID(), "OFFICE", "Office",
                LocalDate.of(2026, 12, 1), null, List.of(shifts));
    }

    private UpdateProjectRequest updateProject(UpdateShiftRequest... shifts) {
        return new UpdateProjectRequest("Updated " + UUID.randomUUID(), "OFFICE", "Office",
                LocalDate.of(2026, 12, 1), null, List.of(shifts));
    }

    private UpdateShiftRequest morningShift(UUID id) {
        return new UpdateShiftRequest(id, morning.name(), morning.startTime(), morning.endTime(), null, null);
    }

    @Test
    void ownsShiftsAndAllowsTheSameNameAcrossProjects() {
        var evening = new CreateShiftRequest("Evening", LocalTime.of(17, 0), LocalTime.of(21, 0), null, null);
        var created = service.create(manager, project(evening, morning));
        verify(users).getActiveUser(manager);
        var second = service.create(manager, project(morning));
        entityManager.flush();
        entityManager.clear();

        assertEquals(created, service.get(created.id()));
        assertTrue(service.list().contains(created));
        var shiftId = created.shifts().getFirst().id();
        assertNotEquals(shiftId, second.shifts().getFirst().id());
        assertEquals(created.id(), entityManager.find(Shift.class, shiftId).getProject().getId());

        var renamed = new UpdateShiftRequest(shiftId, "Day", morning.startTime(), morning.endTime(), null, null);
        var updated = service.update(created.id(), updateProject(renamed));
        entityManager.flush();
        entityManager.clear();
        assertEquals(shiftId, updated.shifts().getFirst().id());
        assertNull(entityManager.find(Shift.class, created.shifts().getLast().id()));
        assertEquals(updated, service.get(created.id()));

        service.delete(created.id());
        entityManager.flush();
        entityManager.clear();
        assertNull(entityManager.find(Shift.class, shiftId));
        assertEquals(second, service.get(second.id()));
    }

    @Test
    void rejectsDuplicateNamesWithinOneProject() {
        var duplicate = new CreateShiftRequest(" Morning ", morning.startTime(), morning.endTime(), null, null);
        assertThrows(InvalidShiftSelectionException.class, () -> service.create(manager, project(morning, duplicate)));
    }

    @Test
    void keepsExistingShiftByIdAndReturnsIdForNewShift() {
        var created = service.create(manager, project(morning));
        var evening = new UpdateShiftRequest(null, "Evening", LocalTime.of(17, 0), LocalTime.of(21, 0), null, null);
        var updated = service.update(created.id(), updateProject(evening, morningShift(created.shifts().getFirst().id())));

        assertEquals(2, updated.shifts().size());
        assertEquals(created.shifts().getFirst(), updated.shifts().getFirst());
        assertNotNull(updated.shifts().getLast().id());
        entityManager.clear();
        assertEquals(updated, service.get(created.id()));
    }

    @Test
    void updatesMatchingShiftRemovesOmittedShiftAndAddsNewShift() {
        var evening = new CreateShiftRequest("Evening", LocalTime.of(17, 0), LocalTime.of(21, 0), null, null);
        var created = service.create(manager, project(morning, evening));
        UUID morningId = created.shifts().getFirst().id();
        UUID eveningId = created.shifts().getLast().id();
        var night = new UpdateShiftRequest(null, "Night", LocalTime.of(21, 0), LocalTime.of(23, 0), null, null);

        var renamed = new UpdateShiftRequest(morningId, "Day", morning.startTime(), morning.endTime(), null, null);
        var updated = service.update(created.id(), updateProject(night, renamed));
        entityManager.clear();

        assertEquals(2, updated.shifts().size());
        assertEquals(morningId, updated.shifts().getFirst().id());
        assertEquals("Day", updated.shifts().getFirst().name());
        assertEquals("Night", updated.shifts().getLast().name());
        assertNotEquals(eveningId, updated.shifts().getLast().id());
        assertNull(entityManager.find(Shift.class, eveningId));
        assertEquals(updated, service.get(created.id()));
    }

    @Test
    void keepsRequestedIdEvenWhenRenamedToTheOmittedShiftsName() {
        var evening = new CreateShiftRequest("Evening", LocalTime.of(17, 0), LocalTime.of(21, 0), null, null);
        var created = service.create(manager, project(morning, evening));
        UUID morningId = created.shifts().getFirst().id();
        UUID eveningId = created.shifts().getLast().id();
        var renamed = new UpdateShiftRequest(morningId, evening.name(), morning.startTime(), morning.endTime(), null, null);

        var updated = service.update(created.id(), updateProject(renamed));
        entityManager.clear();

        assertEquals(1, updated.shifts().size());
        assertEquals(morningId, updated.shifts().getFirst().id());
        assertEquals("Evening", updated.shifts().getFirst().name());
        assertNull(entityManager.find(Shift.class, eveningId));
        assertEquals(updated, service.get(created.id()));
    }

    @Test
    void createsNewShiftWhenOnlyTheNameMatches() {
        var created = service.create(manager, project(morning));
        UUID oldId = created.shifts().getFirst().id();

        var updated = service.update(created.id(), updateProject(morningShift(null)));

        entityManager.clear();
        assertNotEquals(oldId, updated.shifts().getFirst().id());
        assertNull(entityManager.find(Shift.class, oldId));
        assertEquals(updated, service.get(created.id()));
    }

    @Test
    void rejectsTwoReferencesToTheSameShift() {
        var created = service.create(manager, project(morning));
        var shiftId = created.shifts().getFirst().id();
        var renamed = new UpdateShiftRequest(shiftId, "Day", morning.startTime(), morning.endTime(), null, null);

        assertThrows(InvalidShiftSelectionException.class, () -> service.update(created.id(), updateProject(renamed, morningShift(shiftId))));
    }

    @Test
    void signupCanLookUpOnlyMatchingShiftsWithoutManagerAuthentication() {
        var first = service.create(manager, project(morning));
        var second = service.create(manager, project(morning));
        UUID shiftId = first.shifts().getFirst().id();
        entityManager.flush();
        entityManager.clear();

        SecurityContextHolder.clearContext();
        Shift shift = shiftRepository.findByIdAndProjectId(shiftId, first.id()).orElseThrow();
        assertEquals(first.id(), shift.getProject().getId());
        assertTrue(shiftRepository.findByIdAndProjectId(shiftId, second.id()).isEmpty());
    }

    @Test
    void cannotMoveAShiftBetweenProjects() {
        var first = service.create(manager, project(morning));
        var second = service.create(manager, project(morning));
        var foreign = new UpdateShiftRequest(first.shifts().getFirst().id(), "Day",
                morning.startTime(), morning.endTime(), null, null);
        assertThrows(InvalidShiftSelectionException.class, () -> service.update(second.id(), updateProject(foreign)));
    }
}
