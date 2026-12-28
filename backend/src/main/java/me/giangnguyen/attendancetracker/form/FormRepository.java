package me.giangnguyen.attendancetracker.form;

import jakarta.persistence.LockModeType;
import me.giangnguyen.attendancetracker.form.type.FormWithWorkflowStatus;
import me.giangnguyen.attendancetracker.form.type.FormType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FormRepository extends JpaRepository<Form, UUID> {
    boolean existsByTypeAndName(FormType type, String name);

    boolean existsByTypeAndNameAndIdNot(FormType type, String name, UUID id);

    @NativeQuery("""
            SELECT f.id, f.type, f.name, w.id IS NOT NULL AS configured,
                   CASE WHEN :showWorkflow THEN w.name END AS workflow_name
            FROM form f
            LEFT JOIN approval_workflows w ON w.form_id = f.id AND w.is_active
                AND EXISTS (SELECT FROM approval_steps s WHERE s.workflow_id = w.id)
            WHERE (CAST(:id AS uuid) IS NULL OR f.id = :id)
              AND (:search = '' OR unaccent(f.name) ILIKE CONCAT('%', unaccent(:#{escape(#search)}), '%'))
            ORDER BY f.type, f.name
            """)
    List<FormWithWorkflowStatus> findFormsWithWorkflowStatus(
            @Param("id") UUID id,
            @Param("search") String search,
            @Param("showWorkflow") boolean showWorkflow);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT f FROM Form f WHERE f.id = :id")
    Optional<Form> findForUpdate(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT f FROM Form f WHERE f.id = :id")
    Optional<Form> findForSubmission(@Param("id") UUID id);

    @NativeQuery("""
            SELECT EXISTS (SELECT FROM requests WHERE form_id = :id)
                OR EXISTS (SELECT FROM approval_workflows WHERE form_id = :id)
            """)
    boolean isInUse(@Param("id") UUID id);

    @NativeQuery("SELECT EXISTS (SELECT FROM requests WHERE form_id = :id)")
    boolean hasRequests(@Param("id") UUID id);
}
