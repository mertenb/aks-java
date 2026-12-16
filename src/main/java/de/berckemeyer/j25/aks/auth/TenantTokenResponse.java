package de.berckemeyer.j25.aks.auth;

public record TenantTokenResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        String refreshToken,
        long refreshExpiresIn) {
}
