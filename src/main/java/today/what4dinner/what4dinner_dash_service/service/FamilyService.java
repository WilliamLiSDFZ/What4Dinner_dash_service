package today.what4dinner.what4dinner_dash_service.service;

import today.what4dinner.what4dinner_dash_service.dto.FamilyInfo;
import today.what4dinner.what4dinner_dash_service.dto.FamilyInviteResponse;

import java.util.UUID;

public interface FamilyService {

    /**
     * The family the given user belongs to, including its members and a signed URL for the
     * background image (null when there is none).
     *
     * @throws org.springframework.web.server.ResponseStatusException 401 if the user row is gone;
     *         404 if the family row is gone
     */
    FamilyInfo getFamilyForUser(UUID userId);
    /**
     * Issues a one-time invite code for the user's family, valid for 24 hours.
     *
     * @throws org.springframework.web.server.ResponseStatusException 401 if the user row is gone;
     *         503 if invite storage is unavailable
     */
    FamilyInviteResponse createInvite(UUID userId);

    /**
     * Redeems an invite code, moving the user into the code's family. The code is consumed.
     * If the user's previous family is left with no members, it is deleted together with
     * all its recipes and ingredients.
     *
     * @return the family the user now belongs to
     * @throws org.springframework.web.server.ResponseStatusException 400 if the code is blank;
     *         401 if the user row is gone; 404 if the code is unknown, expired, already used,
     *         or its family no longer exists; 409 if the user is already in that family;
     *         503 if invite storage is unavailable
     */
    FamilyInfo joinFamily(UUID userId, String code);
}
