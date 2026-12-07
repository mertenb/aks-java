package de.berckemeyer.j25.aks.tenantuser;

public record CreateTenantUserRequest(String email, String password, String role) {
}
