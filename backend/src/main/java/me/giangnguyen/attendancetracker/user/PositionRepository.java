package me.giangnguyen.attendancetracker.user;

import me.giangnguyen.attendancetracker.user.dto.PositionResponse;
import me.giangnguyen.attendancetracker.user.dto.SignupOptions;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface PositionRepository extends JpaRepository<Position, UUID> {
    @Query("select p.id, p.name, p.level from Position p order by p.level, p.name, p.id")
    List<SignupOptions.Option> findSignupPositions();

    @Query("""
            select p.id, p.name, p.level, (select count(u) from User u where u.position = p)
            from Position p
            order by p.level desc, p.name, p.id
            """)
    List<PositionResponse> findPositionsWithUserCount();

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, UUID id);
}
