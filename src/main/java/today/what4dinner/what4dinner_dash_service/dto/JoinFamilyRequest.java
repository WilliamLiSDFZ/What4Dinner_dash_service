package today.what4dinner.what4dinner_dash_service.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Body of {@code POST /v1/family/join}. */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class JoinFamilyRequest {

    private String code;
}
