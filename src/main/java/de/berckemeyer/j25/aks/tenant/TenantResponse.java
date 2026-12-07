package de.berckemeyer.j25.aks.tenant;

public record TenantResponse(Long id, String name, Long adminUserId, String adminEmail) {
}
