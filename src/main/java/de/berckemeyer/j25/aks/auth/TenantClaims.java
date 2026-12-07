package de.berckemeyer.j25.aks.auth;

import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;

public final class TenantClaims {
    private TenantClaims() {
    }

    public static Long tenantId(Jwt jwt) {
        Number tenantId = jwt.getClaim("tenant_id");
        if (tenantId == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "JWT has no tenant");
        }
        return tenantId.longValue();
    }
}
