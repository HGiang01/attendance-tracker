package me.giangnguyen.attendancetracker.request;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface RequestRepository extends JpaRepository<Request, UUID> {
    @Query("""
            select r from Request r
            where r.user.id = :userId and :date between r.startDate and r.endDate
              and r.status = 'APPROVED' and r.requestTypeCode in ('LEAVE', 'FIELD', 'BUSINESS_TRIP')
            """)
    Optional<Request> findApprovedRequestForDate(@Param("userId") UUID userId, @Param("date") LocalDate date);
}
