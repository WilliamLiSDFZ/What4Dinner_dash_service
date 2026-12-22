package today.what4dinner.what4dinner_dash_service.repository;

import today.what4dinner.what4dinner_dash_service.dto.FamilyMember;
import today.what4dinner.what4dinner_dash_service.dto.UserProfile;
import today.what4dinner.what4dinner_dash_service.model.User;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends CrudRepository<User, UUID> {

    /**
     * Resolves the family a user belongs to. Every user is required to be in a family,
     * so an empty result means the user row is gone.
     */
    @Query("SELECT family_id FROM users WHERE id = :userId")
    Optional<UUID> findFamilyIdById(@Param("userId") UUID userId);

    /**
     * Profile of a single user. The column list is explicit so {@code password_hash} can
     * never leak into a response by accident.
     */
    @Query("""
            SELECT id, family_id, email, username, activated, seen_tour_version, created_at, updated_at
            FROM users
            WHERE id = :userId
            """)
    Optional<UserProfile> findProfileById(@Param("userId") UUID userId);

    /** Everyone in a family, oldest member first. */
    @Query("SELECT id, username, email FROM users WHERE family_id = :familyId ORDER BY created_at")
    List<FamilyMember> findMembersByFamilyId(@Param("familyId") UUID familyId);

    /** Moves the user into another family. Callers must verify the target family exists. */
    @Modifying
    @Query("UPDATE users SET family_id = :familyId, updated_at = now() WHERE id = :userId")
    void updateFamilyId(@Param("userId") UUID userId, @Param("familyId") UUID familyId);

    @Query("SELECT count(*) FROM users WHERE family_id = :familyId")
    long countByFamilyId(@Param("familyId") UUID familyId);

    /**
     * Drops the user's favorites on a family's recipes. Needed when the user leaves that
     * family: {@code GET /v1/favorite} is keyed by user only, so leftover rows would keep
     * exposing the old family's recipes.
     */
    @Modifying
    @Query("""
            DELETE FROM favorites
            WHERE user_id = :userId
              AND recipe_id IN (SELECT id FROM recipes WHERE family_id = :familyId)
            """)
    void deleteFavoritesInFamily(@Param("userId") UUID userId, @Param("familyId") UUID familyId);

    /** Same as {@link #deleteFavoritesInFamily}, for likes. */
    @Modifying
    @Query("""
            DELETE FROM recipe_likes
            WHERE user_id = :userId
              AND recipe_id IN (SELECT id FROM recipes WHERE family_id = :familyId)
            """)
    void deleteLikesInFamily(@Param("userId") UUID userId, @Param("familyId") UUID familyId);
}
