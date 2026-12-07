package de.berckemeyer.j25.aks.auth;

public record LoginRequest(String email, String password, Long tenantId) {
}
