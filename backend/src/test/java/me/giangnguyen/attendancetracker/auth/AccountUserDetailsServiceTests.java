package me.giangnguyen.attendancetracker.auth;

import me.giangnguyen.attendancetracker.user.User;
import me.giangnguyen.attendancetracker.user.UserRepository;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AccountUserDetailsServiceTests {
    private final UserRepository repository = mock(UserRepository.class);
    private final AccountUserDetailsService service = new AccountUserDetailsService(repository);
    private final String email = "user@example.com";

    @Test
    void loadsCredentialsAndRoleByNormalizedEmail() {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash("{bcrypt}storedHash");
        user.setRole("EMPLOYEE");
        user.setIsActive(true);
        when(repository.findByEmail(email)).thenReturn(Optional.of(user));

        var details = service.loadUserByUsername(" USER@example.com ");
        assertEquals(email, details.getUsername());
        assertEquals(user.getPasswordHash(), details.getPassword());
        assertEquals("ROLE_EMPLOYEE", details.getAuthorities().iterator().next().getAuthority());
        assertTrue(details.isEnabled());

        user.setIsActive(false);
        assertFalse(service.loadUserByUsername(email).isEnabled());
    }

    @Test
    void rejectsMissingAccountOrPassword() {
        assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername(" "));
        assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername(email));
        when(repository.findByEmail(email)).thenReturn(Optional.of(new User()));
        assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername(email));
    }
}
