package me.giangnguyen.attendancetracker.audit;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import me.giangnguyen.attendancetracker.audit.type.AuditAction;

public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {
    @Query("""
            select a from AuditLog a
            where a.createdAt >= :since and a.createdAt < :until
              and (:action is null or a.action = :action)
              and (:search = '' or function(unaccent as String, concat(a.actorName, ' ', a.targetName))
                   ilike concat('%', function(unaccent as String, :search), '%') escape '!')
            order by a.createdAt desc, a.id desc
            """)
    Page<AuditLog> findAuditLogs(
            @Param("search") String search,
            @Param("action") AuditAction action,
            @Param("since") OffsetDateTime since,
            @Param("until") OffsetDateTime until,
            Pageable pageable);
}
