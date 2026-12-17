package me.giangnguyen.attendancetracker.user;

import me.giangnguyen.attendancetracker.user.dto.SignupOptions;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface PositionRepository extends JpaRepository<Position, UUID> {
    @Query("select p.id, p.name from Position p order by p.name, p.id")
    List<SignupOptions.Option> findSignupPositions();
}
