package me.giangnguyen.attendancetracker.auth;

import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.user.UserRepository;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AccountUserDetailsService implements UserDetailsService {
    private final UserRepository userRepository;

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) {
        if (username == null || username.isBlank()) {
            throw new UsernameNotFoundException("User not found");
        }
        var user = userRepository.findByEmail(username.strip().toLowerCase(Locale.ROOT))
                .filter(account -> account.getPasswordHash() != null && !account.getPasswordHash().isBlank())
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));

        return User.withUsername(user.getEmail())
                .password(user.getPasswordHash())
                .authorities(user.getRole())
                .disabled(!Boolean.TRUE.equals(user.getIsActive()))
                .build();
    }
}
