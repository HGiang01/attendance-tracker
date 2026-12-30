package me.giangnguyen.attendancetracker.admin;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

public interface StoredFileDeletionRepository extends JpaRepository<StoredFileDeletion, UUID> {
    List<StoredFileDeletion> findTop50ByErrorIsNotNullOrderByObjectKey();

    // Each file is settled on its own, so one failure does not undo the others.
    @Transactional
    @Modifying
    @Query("delete from StoredFileDeletion f where f.id = :id")
    void deleteFinished(@Param("id") UUID id);

    @Transactional
    @Modifying
    @Query("update StoredFileDeletion f set f.error = :error where f.id = :id")
    void saveError(@Param("id") UUID id, @Param("error") String error);
}
