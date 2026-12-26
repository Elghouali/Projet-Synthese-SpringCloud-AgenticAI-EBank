package ma.enset.synthese.notification.security;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;

/**
 *
 * @author Zakariae ELGHOUALI
 */
public final class AccessScope {

    private AccessScope() {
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
