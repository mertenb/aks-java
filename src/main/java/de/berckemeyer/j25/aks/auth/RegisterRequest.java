package de.berckemeyer.j25.aks.auth;

public record RegisterRequest(String tenantName, String tenantLocation, String email, String password) {
}
