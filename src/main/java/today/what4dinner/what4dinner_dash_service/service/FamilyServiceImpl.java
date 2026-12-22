package today.what4dinner.what4dinner_dash_service.service;

import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import today.what4dinner.what4dinner_dash_service.dto.FamilyInfo;
import today.what4dinner.what4dinner_dash_service.dto.FamilyInviteResponse;
import today.what4dinner.what4dinner_dash_service.model.Family;
import today.what4dinner.what4dinner_dash_service.repository.FamilyRepository;
import today.what4dinner.what4dinner_dash_service.repository.UserRepository;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Supplier;

@Service
public class FamilyServiceImpl implements FamilyService {

    /** Redis key {@code family:invite:{code}} holds the inviting family's id. */
    private static final String INVITE_KEY_PREFIX = "family:invite:";

    private static final Duration INVITE_TTL = Duration.ofHours(24);

    /** Uppercase letters and digits minus the look-alikes 0/O and 1/I, so codes are easy to type. */
    private static final String INVITE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private static final int INVITE_LENGTH = 8;

    /** Collisions are vanishingly rare at 32^8 codes; this only bounds the retry loop. */
    private static final int INVITE_MAX_ATTEMPTS = 5;

    private final SecureRandom random = new SecureRandom();

    private final FamilyRepository familyRepository;

    private final UserRepository userRepository;

    private final ImageUploadService imageUploadService;

    private final StringRedisTemplate redis;

    public FamilyServiceImpl(FamilyRepository familyRepository,
                             UserRepository userRepository,
                             ImageUploadService imageUploadService,
                             StringRedisTemplate redis) {
        this.familyRepository = familyRepository;
        this.userRepository = userRepository;
        this.imageUploadService = imageUploadService;
        this.redis = redis;
    }

    @Override
    public FamilyInfo getFamilyForUser(UUID userId) {
        UUID familyId = familyOf(userId);
        Family family = familyRepository.findById(familyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Family not found"));

        // createReadUrl already yields null for a null/blank key, so "no background image"
        // needs no special case here.
        String backgroundImageUrl = imageUploadService.createReadUrl(family.getBackgroundImageKey());

        return new FamilyInfo(
                family.getId(),
                family.getFamilyName(),
                backgroundImageUrl,
                family.getTimezone(),
                family.getCurrencyUnit(),
                family.getCreatedAt(),
                userRepository.findMembersByFamilyId(familyId));
    }

    @Override
    public FamilyInviteResponse createInvite(UUID userId) {
        UUID familyId = familyOf(userId);
        for (int attempt = 0; attempt < INVITE_MAX_ATTEMPTS; attempt++) {
            String code = newInviteCode();
            Instant expiresAt = Instant.now().plus(INVITE_TTL);
            // SET NX: never overwrite a live code that belongs to another family.
            Boolean stored = withRedis(() -> redis.opsForValue()
                    .setIfAbsent(INVITE_KEY_PREFIX + code, familyId.toString(), INVITE_TTL));
            if (Boolean.TRUE.equals(stored)) {
                return new FamilyInviteResponse(code, expiresAt);
            }
        }
        throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Could not allocate an invite code");
    }

    /**
     * {@code @Transactional} is required, not decorative: the Spring Data JDBC repository
     * proxy carries {@code @Transactional(readOnly = true)} metadata, and PostgreSQL
     * rejects writes inside a read-only transaction. It also makes the move and the
     * old-family cleanup all-or-nothing.
     */
    @Override
    @Transactional
    public FamilyInfo joinFamily(UUID userId, String code) {
        if (code == null || code.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "code is required");
        }
        String key = INVITE_KEY_PREFIX + code.trim().toUpperCase(Locale.ROOT);
        UUID oldFamilyId = familyOf(userId);

        // Peek first so a request that is going to be rejected does not burn the code.
        String peeked = withRedis(() -> redis.opsForValue().get(key));
        if (peeked == null) {
            throw invalidCode();
        }
        if (UUID.fromString(peeked).equals(oldFamilyId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Already a member of this family");
        }

        // GETDEL is atomic, so exactly one concurrent redeemer gets the value; that is what
        // makes the code single-use. If the database work below fails, the code stays
        // consumed and the inviter has to issue a new one.
        String consumed = withRedis(() -> redis.opsForValue().getAndDelete(key));
        if (consumed == null) {
            throw invalidCode();
        }
        UUID newFamilyId = UUID.fromString(consumed);

        // Lock both families in a fixed order (avoids deadlock when two users swap families).
        // Locking the old one stops two last members leaving at once from both seeing the
        // other still present; locking the new one stops it being deleted under us.
        boolean oldFirst = oldFamilyId.compareTo(newFamilyId) < 0;
        if (oldFirst) {
            familyRepository.lockById(oldFamilyId);
        }
        boolean newFamilyExists = familyRepository.lockById(newFamilyId).isPresent();
        if (!oldFirst) {
            familyRepository.lockById(oldFamilyId);
        }
        if (!newFamilyExists) {
            throw invalidCode();
        }

        userRepository.deleteFavoritesInFamily(userId, oldFamilyId);
        userRepository.deleteLikesInFamily(userId, oldFamilyId);
        userRepository.updateFamilyId(userId, newFamilyId);

        if (userRepository.countByFamilyId(oldFamilyId) == 0) {
            // Order matters: embeddings reference recipes/ingredients without an FK, and
            // ingredients are still referenced until the recipes (and their cascades) are gone.
            familyRepository.deleteEmbeddingsByFamilyId(oldFamilyId);
            familyRepository.deleteRecipesByFamilyId(oldFamilyId);
            familyRepository.deleteIngredientsByFamilyId(oldFamilyId);
            familyRepository.deleteFamilyById(oldFamilyId);
        }

        return getFamilyForUser(userId);
    }

    private UUID familyOf(UUID userId) {
        return userRepository.findFamilyIdById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Unknown user"));
    }

    private String newInviteCode() {
        StringBuilder code = new StringBuilder(INVITE_LENGTH);
        for (int i = 0; i < INVITE_LENGTH; i++) {
            code.append(INVITE_ALPHABET.charAt(random.nextInt(INVITE_ALPHABET.length())));
        }
        return code.toString();
    }

    /** Unknown, expired, already-used and dangling codes are deliberately indistinguishable. */
    private static ResponseStatusException invalidCode() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Invalid or expired invite code");
    }

    /**
     * Turns a Redis outage into a 503 instead of a 500, as {@code RedisAiTaskStore} does,
     * keeping the cause so connection-refused, auth failure and timeout can be told apart.
     */
    private static <T> T withRedis(Supplier<T> call) {
        try {
            return call.get();
        } catch (DataAccessException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Invite storage is unavailable", e);
        }
    }
}
