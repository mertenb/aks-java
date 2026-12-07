package de.berckemeyer.j25.aks.tenant;

public record CreateTenantRequest(String name, String adminEmail, String adminPassword) {
}
