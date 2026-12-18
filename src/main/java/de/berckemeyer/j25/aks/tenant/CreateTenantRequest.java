package de.berckemeyer.j25.aks.tenant;

public record CreateTenantRequest(String name, String location, String adminEmail, String adminPassword) {
}
