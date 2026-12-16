package me.giangnguyen.attendancetracker.user;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {
    @Query(value = """
            SELECT * FROM users WHERE email = :email
            ORDER BY is_active DESC, created_at DESC, id DESC LIMIT 1
            """, nativeQuery = true)
    Optional<User> findByEmail(@Param("email") String email);

    // Fall back to the latest pending signup so login can still report inactive status.
    @Query(value = """
            SELECT * FROM users WHERE email = :account OR citizen_id = :account
            ORDER BY is_active DESC, created_at DESC, id DESC LIMIT 1
            """, nativeQuery = true)
    Optional<User> findByAccount(@Param("account") String account);

    @Query(value = """
            SELECT EXISTS (
                SELECT 1 FROM users
                WHERE is_active AND (email = :email OR citizen_id = :citizenId
                    OR right(phone_number, 9) = right(:phoneNumber, 9))
            )
            """, nativeQuery = true)
    boolean existsActiveAccount(@Param("email") String email, @Param("citizenId") String citizenId,
                                @Param("phoneNumber") String phoneNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<User> findForUpdateById(@Param("userId") UUID userId);
}
