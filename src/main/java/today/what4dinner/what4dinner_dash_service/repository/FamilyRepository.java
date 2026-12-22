package today.what4dinner.what4dinner_dash_service.repository;

import today.what4dinner.what4dinner_dash_service.model.Family;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

/**
 * The inherited {@code findById} is all this needs — the family is always looked up by
 * the id resolved from the caller's JWT, never by anything from the request.
 */
public interface FamilyRepository extends CrudRepository<Family, UUID> {

    /**
     * Partial update of the family settings. COALESCE gives PATCH semantics in a single
     * atomic statement: a null argument leaves that column at its current value, so there
     * is no read-modify-write race.
     */
    @Modifying
    @Query("""
            UPDATE family
            SET timezone = COALESCE(:timezone, timezone),
                currency_unit = COALESCE(:currencyUnit, currency_unit)
            WHERE id = :familyId
            """)
    void updateSettings(@Param("familyId") UUID familyId,
                        @Param("timezone") String timezone,
                        @Param("currencyUnit") String currencyUnit);

    /**
     * Row-locks the family for the rest of the transaction. Used when a member leaves, so
     * two last members leaving at once cannot each see the other still present and leave
     * an empty family behind.
     */
    @Query("SELECT id FROM family WHERE id = :familyId FOR UPDATE")
    Optional<UUID> lockById(@Param("familyId") UUID familyId);

    /**
     * {@code embeddings} has no foreign key (polymorphic {@code owner_id}), so nothing
     * cascades to it — it must be cleared explicitly, before the owners are deleted.
     */
    @Modifying
    @Query("""
            DELETE FROM embeddings
            WHERE (owner_type = 'recipe'
                   AND owner_id IN (SELECT id FROM recipes WHERE family_id = :familyId))
               OR (owner_type = 'ingredient'
                   AND owner_id IN (SELECT id FROM ingredients WHERE family_id = :familyId))
            """)
    void deleteEmbeddingsByFamilyId(@Param("familyId") UUID familyId);

    /**
     * Cascades to steps, step ingredients, images, recipe ingredients, tags, favorites,
     * likes and shopping-list rows.
     */
    @Modifying
    @Query("DELETE FROM recipes WHERE family_id = :familyId")
    void deleteRecipesByFamilyId(@Param("familyId") UUID familyId);

    /** Must run after {@link #deleteRecipesByFamilyId}, which removes every reference to these rows. */
    @Modifying
    @Query("DELETE FROM ingredients WHERE family_id = :familyId")
    void deleteIngredientsByFamilyId(@Param("familyId") UUID familyId);

    @Modifying
    @Query("DELETE FROM family WHERE id = :familyId")
    void deleteFamilyById(@Param("familyId") UUID familyId);
}
