package me.giangnguyen.attendancetracker.consent;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.consent.dto.ConsentRequest;
import me.giangnguyen.attendancetracker.consent.dto.ConsentResponse;
import me.giangnguyen.attendancetracker.consent.exception.ConsentVersionOutdatedException;
import me.giangnguyen.attendancetracker.consent.exception.LocationPhotoConsentRequiredException;
import me.giangnguyen.attendancetracker.consent.type.ConsentPurpose;
import me.giangnguyen.attendancetracker.user.User;
import me.giangnguyen.attendancetracker.user.UserService;

@Service
@RequiredArgsConstructor
public class ConsentService {
    private final UserConsentRepository userConsentRepository;
    private final UserService userService;

    @Transactional(readOnly = true)
    public List<ConsentResponse> getUserConsents(UUID userId) {
        userService.getActiveUser(userId);
        return userConsentRepository.findByUserIdOrderByGrantedAtDesc(userId).stream()
                .map(this::toConsentResponse)
                .toList();
    }

    @Transactional
    public List<ConsentResponse> grantConsent(UUID userId, ConsentRequest request) {
        User user = userService.lockActiveUser(userId);
        if (!hasActiveConsent(userId, request.purpose())) {
            saveConsent(user, request.purpose(), request.version());
        }

        return getUserConsents(userId);
    }

    @Transactional
    public void saveConsent(User user, ConsentPurpose purpose, int version) {
        if (version != purpose.getCurrentVersion()) {
            throw new ConsentVersionOutdatedException();
        }

        UserConsent consent = new UserConsent();
        consent.setUser(user);
        consent.setPurpose(purpose);
        consent.setVersion(version);
        consent.setGrantedAt(OffsetDateTime.now());
        userConsentRepository.save(consent);
    }

    // Locking the user makes a punch in progress finish before the withdrawal takes effect.
    @Transactional
    public List<ConsentResponse> withdrawLocationPhotoConsent(UUID userId) {
        userService.lockActiveUser(userId);
        OffsetDateTime withdrawnAt = OffsetDateTime.now();
        userConsentRepository.findByUserIdAndPurposeAndWithdrawnAtIsNull(userId, ConsentPurpose.LOCATION_PHOTO)
                .forEach(consent -> consent.setWithdrawnAt(withdrawnAt));

        return getUserConsents(userId);
    }

    @Transactional(readOnly = true)
    public void requireLocationPhotoConsent(UUID userId) {
        if (!hasActiveConsent(userId, ConsentPurpose.LOCATION_PHOTO)) {
            throw new LocationPhotoConsentRequiredException();
        }
    }

    private boolean hasActiveConsent(UUID userId, ConsentPurpose purpose) {
        return userConsentRepository.existsByUserIdAndPurposeAndVersionAndWithdrawnAtIsNull(
                userId, purpose, purpose.getCurrentVersion());
    }

    private ConsentResponse toConsentResponse(UserConsent consent) {
        boolean active = consent.getWithdrawnAt() == null
                && consent.getVersion() == consent.getPurpose().getCurrentVersion();
        return new ConsentResponse(consent.getId(), consent.getPurpose(), consent.getVersion(),
                consent.getGrantedAt(), consent.getWithdrawnAt(), active);
    }
}
