package me.giangnguyen.attendancetracker.project;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface ProjectRepository extends JpaRepository<Project, UUID> {
    @EntityGraph(attributePaths = "shifts")
    List<Project> findAllByOrderByNameAsc();

    @EntityGraph(attributePaths = {"shifts", "createdBy"})
    @Query("""
            select p from Project p
            where (:tag = 'ALL' or :tag = case
                when p.startDate > :today then 'UPCOMING'
                when p.endDate < :today then 'ENDED'
                else 'ACTIVE'
            end)
            and (:search = '' or
                function(unaccent as String, concat(p.name, ' ', p.location))
                ilike concat('%', function(unaccent as String, :search), '%') escape '!')
            order by p.name
            """)
    List<Project> search(@Param("search") String search, @Param("tag") String tag,
                         @Param("today") LocalDate today);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Project> findForUpdateById(@Param("id") UUID id);
}
