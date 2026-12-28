package me.giangnguyen.attendancetracker.consent;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import me.giangnguyen.attendancetracker.consent.type.ConsentPurpose;

public interface UserConsentRepository extends JpaRepository<UserConsent, UUID> {
    List<UserConsent> findByUserIdOrderByGrantedAtDesc(UUID userId);

    List<UserConsent> findByUserIdAndPurposeAndWithdrawnAtIsNull(UUID userId, ConsentPurpose purpose);

    boolean existsByUserIdAndPurposeAndVersionAndWithdrawnAtIsNull(
            UUID userId,
            ConsentPurpose purpose,
            Integer version);
}
