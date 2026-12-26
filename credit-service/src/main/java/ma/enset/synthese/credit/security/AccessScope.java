package ma.enset.synthese.credit.security;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;

/**
 *
 * @author Dyae Errahmane ZOUHARI
 */
public final class AccessScope {

    private AccessScope() {
    }

    public static Long visibleCustomer(Authentication authentication) {
        boolean advisor = authentication.getAuthorities().stream()
            .anyMatch(authority -> "ROLE_ADVISOR".equals(authority.getAuthority()));
        return advisor ? null : customer(authentication);
    }

    public static Long customer(Authentication authentication) {
        if (!(authentication instanceof JwtAuthenticationToken token)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Identité vérifiée requise");
        }
        try {
            long id = Long.parseLong(String.valueOf(token.getToken().<Object>getClaim("customer_id")));
            if (id > 0) {
                return id;
            }
        } catch (NumberFormatException ignored) {
            throw missingIdentity();
        }
        throw missingIdentity();
    }

    private static ResponseStatusException missingIdentity() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, "Identité client vérifiée absente");
    }
}
