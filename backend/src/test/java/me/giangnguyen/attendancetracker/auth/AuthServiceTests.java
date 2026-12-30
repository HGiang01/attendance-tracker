package me.giangnguyen.attendancetracker.auth;

import me.giangnguyen.attendancetracker.audit.AuditService;
import me.giangnguyen.attendancetracker.auth.dto.LoginRequest;
import me.giangnguyen.attendancetracker.auth.token.TokenService;
import me.giangnguyen.attendancetracker.auth.dto.SignupRequest;
import me.giangnguyen.attendancetracker.auth.exception.DuplicateAccountException;
import me.giangnguyen.attendancetracker.auth.exception.InvalidCredentialsException;
import me.giangnguyen.attendancetracker.auth.exception.InvalidSignupException;
import me.giangnguyen.attendancetracker.user.User;
import me.giangnguyen.attendancetracker.user.UserRepository;
import me.giangnguyen.attendancetracker.consent.ConsentService;
import me.giangnguyen.attendancetracker.consent.type.ConsentPurpose;
import me.giangnguyen.attendancetracker.project.ProjectService;
import me.giangnguyen.attendancetracker.user.UserService;
import me.giangnguyen.attendancetracker.user.exception.InactiveUserException;
import me.giangnguyen.attendancetracker.auth.token.RefreshTokenRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import me.giangnguyen.attendancetracker.user.Position;
import me.giangnguyen.attendancetracker.user.PositionRepository;
import me.giangnguyen.attendancetracker.project.Project;
import me.giangnguyen.attendancetracker.project.shift.Shift;
import me.giangnguyen.attendancetracker.project.shift.ShiftRepository;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuthServiceTests {
    private final UserRepository users = mock(UserRepository.class);
    private final RefreshTokenRepository refreshTokens = mock(RefreshTokenRepository.class);
    private final TokenService tokens = spy(new TokenService(null, new BCryptPasswordEncoder(4), refreshTokens));
    private final ShiftRepository shiftRepository = mock(ShiftRepository.class);
    private final PositionRepository positions = mock(PositionRepository.class);
    private final UserService userService = new UserService(users, shiftRepository, positions,
            mock(AuditService.class));
    private final ConsentService consentService = mock(ConsentService.class);
    private final AuthService service = new AuthService(userService, mock(ProjectService.class), tokens, consentService,
            mock(StringRedisTemplate.class), mock(JavaMailSender.class));
    private final SignupRequest signup = new SignupRequest("An", "secret", "012345678901", "An@example.com", "0912345678",
            UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), SignupRequest.WorkMode.OFFICE, 1);

    @Test
    void refreshUsesCurrentRoleAndLogoutRevokesOnlyTheMatchingHash() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setRole("MANAGER");
        String hash = tokens.hashRefreshToken("cookie");
        when(refreshTokens.findActiveOwner(eq(hash), any())).thenReturn(Optional.of(user));
        doReturn("access").when(tokens).generateToken(user.getId(), "MANAGER");

        assertEquals("access", service.refresh("cookie").accessToken());
        service.logout("cookie");
        verify(refreshTokens).revoke(hash);
    }

    @Test
    void rejectsMissingOrInvalidRefreshCookiesAndAllowsRepeatedLogout() {
        assertThrows(InvalidCredentialsException.class, () -> service.refresh(null));
        assertThrows(InvalidCredentialsException.class, () -> service.refresh("invalid"));
        service.logout(null);
        verify(refreshTokens, never()).revoke(any());
    }

    private Shift officeShift() {
        Project project = new Project();
        project.setId(signup.defaultProjectId());
        Shift shift = new Shift();
        shift.setId(signup.defaultShiftId());
        shift.setProject(project);
        return shift;
    }

    @Test
    void normalizesEmailAndHashesPasswordBeforeInsert() {
        Position position = new Position();
        position.setLevel((short) 0);
        when(positions.findById(signup.positionId())).thenReturn(Optional.of(position));
        User manager = new User();
        Position managerPosition = new Position();
        managerPosition.setLevel((short) 1);
        manager.setPosition(managerPosition);
        Shift shift = officeShift();
        when(users.findSignupManagerById(signup.managerId())).thenReturn(Optional.of(manager));
        when(shiftRepository.findByIdAndProjectId(signup.defaultShiftId(), signup.defaultProjectId()))
                .thenReturn(Optional.of(shift));

        when(users.save(any())).thenAnswer(call -> call.getArgument(0));
        service.signup(signup);

        var saved = ArgumentCaptor.forClass(User.class);
        verify(users).save(saved.capture());
        User user = saved.getValue();
        assertEquals("an@example.com", user.getEmail());
        assertEquals("0912345678", user.getPhoneNumber());
        assertTrue(tokens.matchesPassword("secret", user.getPasswordHash()));
        assertSame(manager, user.getManager());
        assertSame(position, user.getPosition());
        assertSame(shift.getProject(), user.getDefaultProject());
        assertEquals("OFFICE", user.getDefaultWorkMode());
        assertEquals("EMPLOYEE", user.getRole());
        assertTrue(user.getIsAttendanceRequired());
        assertEquals(signup.defaultShiftId(), user.getDefaultShift().getId());
        assertFalse(user.getIsActive());
        verify(consentService).saveConsent(user, ConsentPurpose.ACCOUNT, 1);
    }

    @Test
    void requiresTheNextLevelWhenAManagerIsProvided() {
        Position position = new Position();
        Position managerPosition = new Position();
        managerPosition.setLevel((short) 2);
        User manager = new User();
        manager.setPosition(managerPosition);
        when(positions.findById(signup.positionId())).thenReturn(Optional.of(position));
        when(users.findSignupManagerById(signup.managerId())).thenReturn(Optional.of(manager));
        when(shiftRepository.findByIdAndProjectId(signup.defaultShiftId(), signup.defaultProjectId()))
                .thenReturn(Optional.of(officeShift()));

        position.setLevel((short) 0);
        assertThrows(InvalidSignupException.class, () -> service.signup(signup));
        position.setLevel((short) 2);
        assertThrows(InvalidSignupException.class, () -> service.signup(signup));
        verify(users, never()).save(any());

        position.setLevel((short) 1);
        service.signup(signup);
        verify(users).save(argThat(user -> user.getManager() == manager
                && "MANAGER".equals(user.getRole()) && user.getIsAttendanceRequired()));
    }

    @Test
    void fieldWorkersMustHaveLevelZeroAndCanOnlyChooseLevelOneManagers() {
        var request = new SignupRequest(signup.fullName(), signup.password(), signup.citizenId(), signup.email(),
                signup.phoneNumber(), signup.positionId(), signup.managerId(), signup.defaultProjectId(),
                signup.defaultShiftId(), SignupRequest.WorkMode.FIELD, 1);
        Position position = new Position();
        Position managerPosition = new Position();
        managerPosition.setLevel((short) 2);
        User manager = new User();
        manager.setPosition(managerPosition);
        when(positions.findById(request.positionId())).thenReturn(Optional.of(position));
        when(users.findSignupManagerById(request.managerId())).thenReturn(Optional.of(manager));
        when(shiftRepository.findByIdAndProjectId(request.defaultShiftId(), request.defaultProjectId()))
                .thenReturn(Optional.of(officeShift()));

        position.setLevel((short) 1);
        assertThrows(InvalidSignupException.class, () -> service.signup(request));
        position.setLevel((short) 2);
        var withoutManager = new SignupRequest(request.fullName(), request.password(), request.citizenId(),
                request.email(), request.phoneNumber(), request.positionId(), null, request.defaultProjectId(),
                request.defaultShiftId(), request.defaultWorkMode(), 1);
        assertThrows(InvalidSignupException.class, () -> service.signup(withoutManager));
        position.setLevel((short) 0);
        assertThrows(InvalidSignupException.class, () -> service.signup(request));
        verify(users, never()).save(any());

        managerPosition.setLevel((short) 1);
        service.signup(request);
        verify(users).save(argThat(user -> user.getManager() == manager && user.getIsAttendanceRequired()
                && "FIELD_WORKER".equals(user.getRole()) && !user.getIsActive()));
    }

    @Test
    void createsInactiveUserWithoutManager() {
        var request = new SignupRequest(signup.fullName(), signup.password(), signup.citizenId(), signup.email(),
                signup.phoneNumber(), signup.positionId(), null, signup.defaultProjectId(), signup.defaultShiftId(),
                signup.defaultWorkMode(), 1);
        Position position = new Position();
        position.setLevel((short) 2);
        when(positions.findById(request.positionId())).thenReturn(Optional.of(position));
        when(shiftRepository.findByIdAndProjectId(request.defaultShiftId(), request.defaultProjectId()))
                .thenReturn(Optional.of(officeShift()));

        service.signup(request);

        verify(users, never()).findSignupManagerById(any());
        verify(users).save(argThat(user -> user.getManager() == null && !user.getIsActive()
                && "MANAGER".equals(user.getRole()) && !user.getIsAttendanceRequired()));
    }

    @Test
    void rejectsUnknownManagerProjectOrPosition() {
        assertThrows(InvalidSignupException.class, () -> service.signup(signup));

        when(users.findSignupManagerById(signup.managerId())).thenReturn(Optional.of(new User()));
        assertThrows(InvalidSignupException.class, () -> service.signup(signup));
        verify(shiftRepository).findByIdAndProjectId(signup.defaultShiftId(), signup.defaultProjectId());

        when(shiftRepository.findByIdAndProjectId(signup.defaultShiftId(), signup.defaultProjectId()))
                .thenReturn(Optional.of(officeShift()));
        assertThrows(InvalidSignupException.class, () -> service.signup(signup));
        verify(positions).findById(signup.positionId());
        verify(users, never()).save(any());
    }

    @Test
    void rejectsShiftFromAnotherProject() {
        when(users.findSignupManagerById(signup.managerId())).thenReturn(Optional.of(new User()));
        when(shiftRepository.findByIdAndProjectId(signup.defaultShiftId(), signup.defaultProjectId()))
                .thenReturn(Optional.empty());
        when(positions.findById(signup.positionId())).thenReturn(Optional.of(new Position()));

        assertThrows(InvalidSignupException.class, () -> service.signup(signup));
        verify(users, never()).save(any());
    }

    @Test
    void rejectsDuplicateAccount() {
        when(users.existsActiveAccount("an@example.com", signup.citizenId(), signup.phoneNumber())).thenReturn(true);
        assertThrows(DuplicateAccountException.class, () -> service.signup(signup));
        verify(users, never()).save(any());
    }

    @Test
    void hashesRefreshTokensAsSha256Hex() {
        String expected = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
        assertEquals(expected, tokens.hashRefreshToken("abc"));
    }

    @Test
    void replacesPresentedTokenOnlyWhenItIsNoLongerValid() {
        User user = account(true);
        doReturn("access").when(tokens).generateToken(user.getId(), "EMPLOYEE");
        String currentHash = tokens.hashRefreshToken("current");
        when(refreshTokens.existsByUserIdAndRefreshTokenAndIsRevokedFalseAndExpiresAtAfter(
                eq(user.getId()), eq(currentHash), any(OffsetDateTime.class)))
                .thenReturn(true, false);

        var request = new LoginRequest(signup.email(), "secret");
        assertNull(service.login(request, "current").refreshToken());
        verify(refreshTokens, never()).replace(any(), any(), any());

        var replacement = service.login(request, "current").refreshToken();
        assertNotNull(replacement);
        String replacementHash = tokens.hashRefreshToken(replacement);
        verify(refreshTokens).replace(eq(user.getId()), eq(replacementHash), any());
    }

    @Test
    void rotatesTokenAcrossEmailAndCitizenIdLogins() {
        User user = account(true);
        doReturn("access").when(tokens).generateToken(user.getId(), "EMPLOYEE");

        var response = service.login(new LoginRequest(signup.email(), "secret"), null);
        assertEquals("access", response.accessToken());
        var first = response.refreshToken();
        var next = service.login(new LoginRequest(signup.citizenId(), "secret"), null).refreshToken();
        assertNotEquals(first, next);
        assertTrue(first.matches("[A-Za-z0-9_-]{43}"));

        String firstHash = tokens.hashRefreshToken(first);
        String nextHash = tokens.hashRefreshToken(next);

        verify(refreshTokens).replace(eq(user.getId()), eq(firstHash), any(OffsetDateTime.class));
        verify(refreshTokens).replace(eq(user.getId()), eq(nextHash), any(OffsetDateTime.class));
    }

    @Test
    void deniesUnknownWrongPasswordAndInactiveAccounts() {
        account(false);
        assertThrows(InvalidCredentialsException.class, () -> service.login(new LoginRequest("unknown", "secret"), null));
        assertThrows(InvalidCredentialsException.class, () -> service.login(new LoginRequest(signup.email(), "bad"), null));
        assertThrows(InactiveUserException.class, () -> service.login(new LoginRequest(signup.email(), "secret"), null));
        verifyNoInteractions(refreshTokens);
    }

    private User account(boolean active) {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setIsActive(active);
        user.setRole("EMPLOYEE");
        user.setPasswordHash(tokens.hashPassword("secret"));
        when(users.findByAccount("an@example.com")).thenReturn(Optional.of(user));
        when(users.findByAccount(signup.citizenId())).thenReturn(Optional.of(user));
        return user;
    }
}
