package ma.enset.synthese.customer.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** A signed, administrator-provisioned customer_id claim; never accept identity from request input. */
public final class AccessScope {
    private AccessScope() {}
    public static Long ownCustomer(Authentication authentication) {
        if (!(authentication instanceof JwtAuthenticationToken token))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Verified identity required");
        if (token.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADVISOR"))) return null;
        Object claim = token.getToken().getClaim("customer_id");
        try {
            long id = Long.parseLong(String.valueOf(claim));
            if (id <= 0) throw new NumberFormatException();
            return id;
        } catch (NumberFormatException ex) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Missing verified customer identity");
        }
    }
    public static void requireOwn(Long own, Long requested) {
        if (own != null && !own.equals(requested))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Resource not found");
    }
}
