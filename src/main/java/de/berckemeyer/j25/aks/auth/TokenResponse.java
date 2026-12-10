package de.berckemeyer.j25.aks.auth;

import java.util.List;

public record TokenResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        String refreshToken,
        long refreshExpiresIn,
        List<TenantInfo> tenants) {
}
