package me.giangnguyen.attendancetracker.project;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import me.giangnguyen.attendancetracker.audit.AuditService;
import me.giangnguyen.attendancetracker.project.shift.Shift;
import me.giangnguyen.attendancetracker.project.shift.ShiftRepository;
import me.giangnguyen.attendancetracker.project.type.ProjectTag;
import me.giangnguyen.attendancetracker.attendance.AttendanceService;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceRequest;
import me.giangnguyen.attendancetracker.project.dto.CreateProjectRequest;
import me.giangnguyen.attendancetracker.project.dto.CreateShiftRequest;
import me.giangnguyen.attendancetracker.project.dto.UpdateProjectRequest;
import me.giangnguyen.attendancetracker.project.dto.UpdateShiftRequest;
import me.giangnguyen.attendancetracker.project.exception.InvalidShiftSelectionException;
import me.giangnguyen.attendancetracker.project.exception.ProjectHasAttendanceException;
import me.giangnguyen.attendancetracker.user.User;
import me.giangnguyen.attendancetracker.user.UserService;

@SpringBootTest
@Transactional
@WithMockUser(roles = "MANAGER")
class ProjectServiceTests {
    private static final java.util.Set<Integer> WORKING_DAYS = java.util.Set.of(1, 3, 5);
    @Autowired
    ProjectService service;
    @Autowired
    AttendanceService attendance;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    ShiftRepository shiftRepository;
    @Autowired
    EntityManager entityManager;
    @MockitoBean
    UserService users;
    @MockitoBean
    AuditService auditService;

    private UUID manager;
    private final CreateShiftRequest morning = new CreateShiftRequest("Morning", LocalTime.of(8, 0),
            LocalTime.of(17, 0), null, null, WORKING_DAYS);

    @BeforeEach
    void setUpManager() {
        var office = service.create(UUID.randomUUID(), project(morning));
        entityManager.flush();
        UUID position = jdbc.queryForObject("insert into positions(name, level) values (?, 0) returning id",
                UUID.class, "Manager " + UUID.randomUUID());
        User creator = createEmployee(position, office.id(), office.shifts().getFirst().id(), "OFFICE", "MANAGER");
        manager = creator.getId();
        when(users.getActiveUser(manager)).thenReturn(creator);
    }

    private CreateProjectRequest project(CreateShiftRequest... shifts) {
        return new CreateProjectRequest("Test " + UUID.randomUUID(), "Office",
                LocalDate.of(2026, 12, 1), null, List.of(shifts));
    }

    private UpdateProjectRequest updateProject(UpdateShiftRequest... shifts) {
        return new UpdateProjectRequest("Updated " + UUID.randomUUID(), "Office",
                LocalDate.of(2026, 12, 1), null, List.of(shifts));
    }

    private UpdateShiftRequest morningShift(UUID id) {
        return new UpdateShiftRequest(id, morning.name(), morning.startTime(), morning.endTime(), null, null,
                WORKING_DAYS);
    }

    @Test
    void filtersByNameLocationAndInclusiveDates() {
        LocalDate today = LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));
        String key = UUID.randomUUID().toString();
        var active = service.create(manager, new CreateProjectRequest("Đo đạc " + key, "Thủ Đức",
                today, today, List.of(morning)));
        var upcoming = service.create(manager, new CreateProjectRequest("B " + key, "Thủ Đức",
                today.plusDays(1), null, List.of(morning)));
        var ended = service.create(manager, new CreateProjectRequest("C " + key, "Thủ Đức",
                today.minusDays(3), today.minusDays(1), List.of(morning)));
        entityManager.flush();
        entityManager.clear();

        var results = service.list("  THU DUC  ", ProjectTag.ACTIVE);
        var ids = results.stream().map(item -> item.project().id()).toList();
        assertTrue(ids.contains(active.id()));
        assertFalse(ids.contains(upcoming.id()));
        assertEquals(upcoming, service.list(key, ProjectTag.UPCOMING).getFirst().project());
        assertFalse(ids.contains(ended.id()));
        assertEquals(3, service.list(key, ProjectTag.ALL).size());
        assertEquals(ended, service.list(key, ProjectTag.ENDED).getFirst().project());
        assertTrue(service.list("Đo đạc " + key, ProjectTag.ENDED).isEmpty());
        assertEquals(active, service.list("DO DAC " + key, ProjectTag.ALL).getFirst().project());
        assertEquals(active, service.list("đO ĐẠC " + key, ProjectTag.ALL).getFirst().project());
        assertTrue(service.list("% " + key, ProjectTag.ALL).isEmpty());
    }

    @Test
    void ownsShiftsAndAllowsTheSameNameAcrossProjects() {
        var evening = new CreateShiftRequest("Evening", LocalTime.of(17, 0), LocalTime.of(21, 0), null, null,
                WORKING_DAYS);
        var created = service.create(manager, project(evening, morning));
        verify(users).getActiveUser(manager);
        var second = service.create(manager, project(morning));
        entityManager.flush();
        entityManager.clear();

        assertEquals(created, service.get(created.id()));
        assertEquals(List.of(1, 3, 5), created.shifts().getFirst().workingDays());
        assertTrue(service.list("", ProjectTag.ALL).stream().anyMatch(item -> created.equals(item.project())));
        var shiftId = created.shifts().getFirst().id();
        assertNotEquals(shiftId, second.shifts().getFirst().id());
        assertEquals(created.id(), entityManager.find(Shift.class, shiftId).getProject().getId());

        var renamed = new UpdateShiftRequest(shiftId, "Day", morning.startTime(), morning.endTime(), null, null,
                WORKING_DAYS);
        var updated = service.update(manager, created.id(), updateProject(renamed));
        entityManager.flush();
        entityManager.clear();
        assertEquals(shiftId, updated.shifts().getFirst().id());
        assertNull(entityManager.find(Shift.class, created.shifts().getLast().id()));
        assertEquals(updated, service.get(created.id()));

        service.delete(manager, created.id());
        entityManager.flush();
        entityManager.clear();
        assertNull(entityManager.find(Shift.class, shiftId));
        assertEquals(second, service.get(second.id()));
    }

    @Test
    void sharedShiftSupportsDifferentWorkModesAndOnlyAnExtensionAfterAttendance() {
        LocalDate start = LocalDate.of(2026, 12, 1);
        String name = "Shared " + UUID.randomUUID();
        var project = service.create(manager, new CreateProjectRequest(name, "Office", start,
                start.plusDays(5), List.of(new CreateShiftRequest("Morning", LocalTime.of(8, 0),
                        LocalTime.of(17, 0), LocalTime.NOON, LocalTime.of(13, 0),
                        java.util.Set.of(1, 2, 3, 4, 5, 6, 7)))));
        UUID shiftId = project.shifts().getFirst().id();
        entityManager.flush();

        UUID position = jdbc.queryForObject("insert into positions(name, level) values (?, 0) returning id",
                UUID.class, name);
        User office = createEmployee(position, project.id(), shiftId, "OFFICE", "EMPLOYEE");
        User field = createEmployee(position, project.id(), shiftId, "FIELD", "FIELD_WORKER");
        when(users.lockActiveUser(office.getId())).thenReturn(office);
        when(users.lockActiveUser(field.getId())).thenReturn(field);
        when(users.getActiveUser(office.getId())).thenReturn(office);
        var today = LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));
        var officeDay = attendance.getUserAttendanceByDate(office.getId(), today);
        var fieldDay = attendance.getUserAttendanceByDate(field.getId(), today);
        entityManager.flush();
        entityManager.clear();

        assertEquals("OFFICE", officeDay.workMode());
        assertEquals("FIELD", fieldDay.workMode());
        assertEquals(4, fieldDay.schedules().size());
        assertEquals(officeDay.shift(), fieldDay.shift());
        assertFalse(attendance.hasAttendanceForProject(project.id()));
        jdbc.update("insert into user_consents(user_id, purpose, version) values (?, 'LOCATION_PHOTO', 1)",
                office.getId());
        attendance.recordAttendance(office.getId(), new AttendanceRequest(BigDecimal.TEN, BigDecimal.ONE), null);
        entityManager.flush();
        entityManager.clear();
        assertEquals(1, attendance.getUserAttendanceByDate(office.getId(), officeDay.date()).schedules().stream()
                .filter(slot -> slot.event() != null).count());
        assertTrue(attendance.hasAttendanceForProject(project.id()));

        var extension = new UpdateProjectRequest(name, "Office", start, start.plusDays(10),
                List.of(new UpdateShiftRequest(shiftId, "Morning", LocalTime.of(8, 0),
                        LocalTime.of(17, 0), LocalTime.NOON, LocalTime.of(13, 0),
                        java.util.Set.of(1, 2, 3, 4, 5, 6, 7))));
        assertEquals(extension.endDate(), service.update(manager, project.id(), extension).endDate());
        entityManager.flush();
        entityManager.clear();
        assertEquals(extension.endDate(), service.get(project.id()).endDate());
        assertThrows(ProjectHasAttendanceException.class, () -> service.update(manager, project.id(), extension));
    }

    private User createEmployee(UUID position, UUID project, UUID shift, String mode, String role) {
        UUID id = UUID.randomUUID();
        String citizenId = String.format("%012d", Math.floorMod(id.getLeastSignificantBits(), 1_000_000_000_000L));
        jdbc.update("""
                insert into users(id, full_name, password_hash, email, citizen_id, position_id, role,
                                  default_project_id, default_shift_id, default_work_mode)
                values (?, 'Test', 'test', ?, ?, ?, ?, ?, ?, ?)
                """, id, id + "@example.test", citizenId, position, role, project, shift, mode);
        return entityManager.find(User.class, id);
    }

    @Test
    void rejectsDuplicateNamesWithinOneProject() {
        var duplicate = new CreateShiftRequest(" Morning ", morning.startTime(), morning.endTime(), null, null,
                WORKING_DAYS);
        assertThrows(InvalidShiftSelectionException.class, () -> service.create(manager, project(morning, duplicate)));
    }

    @Test
    void keepsExistingShiftByIdAndReturnsIdForNewShift() {
        var created = service.create(manager, project(morning));
        var evening = new UpdateShiftRequest(null, "Evening", LocalTime.of(17, 0), LocalTime.of(21, 0), null, null,
                WORKING_DAYS);
        var updated = service.update(manager, created.id(),
                updateProject(evening, morningShift(created.shifts().getFirst().id())));

        assertEquals(2, updated.shifts().size());
        assertEquals(created.shifts().getFirst(), updated.shifts().getFirst());
        assertNotNull(updated.shifts().getLast().id());
        entityManager.clear();
        assertEquals(updated, service.get(created.id()));
    }

    @Test
    void updatesMatchingShiftRemovesOmittedShiftAndAddsNewShift() {
        var evening = new CreateShiftRequest("Evening", LocalTime.of(17, 0), LocalTime.of(21, 0), null, null,
                WORKING_DAYS);
        var created = service.create(manager, project(morning, evening));
        UUID morningId = created.shifts().getFirst().id();
        UUID eveningId = created.shifts().getLast().id();
        var night = new UpdateShiftRequest(null, "Night", LocalTime.of(21, 0), LocalTime.of(23, 0), null, null,
                WORKING_DAYS);

        var renamed = new UpdateShiftRequest(morningId, "Day", morning.startTime(), morning.endTime(), null, null,
                WORKING_DAYS);
        var updated = service.update(manager, created.id(), updateProject(night, renamed));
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
        var evening = new CreateShiftRequest("Evening", LocalTime.of(17, 0), LocalTime.of(21, 0), null, null,
                WORKING_DAYS);
        var created = service.create(manager, project(morning, evening));
        UUID morningId = created.shifts().getFirst().id();
        UUID eveningId = created.shifts().getLast().id();
        var renamed = new UpdateShiftRequest(morningId, evening.name(), morning.startTime(), morning.endTime(), null,
                null, WORKING_DAYS);

        var updated = service.update(manager, created.id(), updateProject(renamed));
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

        var updated = service.update(manager, created.id(), updateProject(morningShift(null)));

        entityManager.clear();
        assertNotEquals(oldId, updated.shifts().getFirst().id());
        assertNull(entityManager.find(Shift.class, oldId));
        assertEquals(updated, service.get(created.id()));
    }

    @Test
    void rejectsTwoReferencesToTheSameShift() {
        var created = service.create(manager, project(morning));
        var shiftId = created.shifts().getFirst().id();
        var renamed = new UpdateShiftRequest(shiftId, "Day", morning.startTime(), morning.endTime(), null, null,
                WORKING_DAYS);

        assertThrows(InvalidShiftSelectionException.class,
                () -> service.update(manager, created.id(), updateProject(renamed, morningShift(shiftId))));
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
                morning.startTime(), morning.endTime(), null, null, WORKING_DAYS);
        assertThrows(InvalidShiftSelectionException.class,
                () -> service.update(manager, second.id(), updateProject(foreign)));
    }
}
