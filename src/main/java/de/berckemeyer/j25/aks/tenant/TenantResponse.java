package de.berckemeyer.j25.aks.tenant;

public record TenantResponse(Long id, String name, String location, Long adminUserId, String adminEmail) {
}
