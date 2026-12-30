package me.giangnguyen.attendancetracker.user;

import java.time.OffsetDateTime;
import jakarta.persistence.LockModeType;
import me.giangnguyen.attendancetracker.user.dto.SignupOptions;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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
            where u.manager.id = :managerId and u.isActive = false and u.lockedAt is null
            order by u.createdAt desc, u.id desc
            """)
    List<User> findPendingUsers(@Param("managerId") UUID managerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select u from User u
            where u.id = :id and u.manager.id = :managerId
                and u.isActive = false and u.lockedAt is null
            """)
    Optional<User> findPendingUserForUpdate(@Param("id") UUID id, @Param("managerId") UUID managerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select u from User u
            where u.id = :id and u.manager is null
                and u.isActive = false and u.lockedAt is null
            """)
    Optional<User> findPendingUserWithoutManagerForUpdate(@Param("id") UUID id);

    // Projects, positions and managers are single references, so fetching them keeps paging in the database.
    @Query(value = """
            select u from User u
            join fetch u.position
            left join fetch u.manager
            join fetch u.defaultProject
            join fetch u.defaultShift
            where (:projectId is null or u.defaultProject.id = :projectId)
              and (:positionId is null or u.position.id = :positionId)
              and (:status = 'ALL' or :status = case
                  when u.isActive = true then 'ACTIVE'
                  when u.lockedAt is null then 'PENDING'
                  else 'LOCKED'
              end)
              and (:search = '' or function(unaccent as String, concat(u.fullName, ' ', u.email))
                   ilike concat('%', function(unaccent as String, :search), '%') escape '!')
            order by u.fullName, u.id
            """, countQuery = """
            select count(u) from User u
            where (:projectId is null or u.defaultProject.id = :projectId)
              and (:positionId is null or u.position.id = :positionId)
              and (:status = 'ALL' or :status = case
                  when u.isActive = true then 'ACTIVE'
                  when u.lockedAt is null then 'PENDING'
                  else 'LOCKED'
              end)
              and (:search = '' or function(unaccent as String, concat(u.fullName, ' ', u.email))
                   ilike concat('%', function(unaccent as String, :search), '%') escape '!')
            """)
    Page<User> findUsers(
            @Param("search") String search,
            @Param("projectId") UUID projectId,
            @Param("positionId") UUID positionId,
            @Param("status") String status,
            Pageable pageable);

    // The fixed order keeps admins who lock each other from deadlocking.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.role = 'ADMIN' and u.isActive = true order by u.id")
    List<User> findActiveAdminsForUpdate();

    boolean existsByManagerId(UUID managerId);

    boolean existsByPositionId(UUID positionId);

    @Query("""
            select u.id, u.fullName, u.position.level
            from User u
            where u.isActive = true and u.role = 'MANAGER' and u.position.level >= 1
            order by u.fullName, u.id
            """)
    List<SignupOptions.Option> findSignupManagers();

    @Query("""
            select u from User u
            where u.id = :id and u.isActive = true and u.role = 'MANAGER' and u.position.level >= 1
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
                WHERE (is_active OR locked_at IS NOT NULL) AND (email = :email OR citizen_id = :citizenId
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
            WHERE is_active = false AND locked_at IS NULL AND (email = :email OR citizen_id = :citizenId)
            """)
    void deleteAllByAccount(@Param("email") String email, @Param("citizenId") String citizenId);

    List<User> findByIsActiveTrueAndRoleAndPositionLevelAndIdNotOrderByFullNameAscIdAsc(
            String role, short level, UUID excludedId);

    // Accounts locked since the start of the period still worked part of it.
    @Query("""
            select u from User u
            join fetch u.position
            where (u.isActive = true or u.lockedAt >= :since) and u.isAttendanceRequired = true
            order by u.fullName, u.id
            """)
    List<User> findUsersWithRequiredAttendanceSince(@Param("since") OffsetDateTime since);

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select u from User u where u.id = :id and u.isActive = true and u.role = 'MANAGER' and u.position.level = :level")
    Optional<User> findApproverForSubmission(@Param("id") UUID id, @Param("level") short level);
}
