package me.giangnguyen.attendancetracker.user;

import jakarta.persistence.LockModeType;
import me.giangnguyen.attendancetracker.user.dto.SignupOptions;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {
    @Query("""
            select u from User u
            join fetch u.position
            join fetch u.manager
            join fetch u.defaultProject
            join fetch u.defaultShift
            where u.manager.id = :managerId and u.isActive = false
            order by u.createdAt desc, u.id desc
            """)
    List<User> findPendingUsers(@Param("managerId") UUID managerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select u from User u
            where u.id = :id and u.manager.id = :managerId
                and u.isActive = false
            """)
    Optional<User> findPendingUserForUpdate(@Param("id") UUID id, @Param("managerId") UUID managerId);

    @Query("""
            select u.id, u.fullName, u.position.level
            from User u
            where u.isActive = true and u.position.level >= 1
            order by u.fullName, u.id
            """)
    List<SignupOptions.Option> findSignupManagers();

    @Query("""
            select u from User u
            where u.id = :id and u.isActive = true and u.position.level >= 1
            """)
    Optional<User> findSignupManagerById(@Param("id") UUID id);

    @Query(value = """
            SELECT * FROM users WHERE email = :email
            ORDER BY is_active DESC, created_at DESC, id DESC LIMIT 1
            """, nativeQuery = true)
    Optional<User> findByEmail(@Param("email") String email);

    // Fall back to the latest pending signup so login can still report inactive status.
    @NativeQuery(value = """
            SELECT * FROM users WHERE email = :account OR citizen_id = :account
            ORDER BY is_active DESC, created_at DESC, id DESC LIMIT 1
            """)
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

    // Updates one column, so a profile edit saved at the same time is not overwritten.
    @Modifying
    @Query("update User u set u.passwordHash = :passwordHash where u.id = :id")
    void updatePasswordHash(@Param("id") UUID id, @Param("passwordHash") String passwordHash);

    // Flush activation before deleting pending duplicates so the approved row survives.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @NativeQuery("""
            DELETE FROM users
            WHERE is_active = false AND (email = :email OR citizen_id = :citizenId)
            """)
    void deleteAllByAccount(@Param("email") String email, @Param("citizenId") String citizenId);

    List<User> findByIsActiveTrueAndRoleAndPositionLevelAndIdNotOrderByFullNameAscIdAsc(
            String role, short level, UUID excludedId);

    @Query("""
            select u from User u
            join fetch u.position
            where u.isActive = true and u.isAttendanceRequired = true
            order by u.fullName, u.id
            """)
    List<User> findUsersWithRequiredAttendance();

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select u from User u where u.id = :id and u.isActive = true and u.role = 'MANAGER' and u.position.level = :level")
    Optional<User> findApproverForSubmission(@Param("id") UUID id, @Param("level") short level);
}
