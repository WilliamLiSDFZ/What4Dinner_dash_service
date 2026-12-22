package today.what4dinner.what4dinner_dash_service.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * A one-time invite code for the caller's family, returned by {@code POST /v1/family/invite}.
 * The code is redeemed with {@code POST /v1/family/join} and stops working after one use
 * or at {@code expiresAt}, whichever comes first.
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class FamilyInviteResponse {

    private String code;

    private Instant expiresAt;
}
