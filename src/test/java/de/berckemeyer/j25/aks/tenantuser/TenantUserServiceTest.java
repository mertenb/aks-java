package de.berckemeyer.j25.aks.tenantuser;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import de.berckemeyer.j25.aks.auth.TenantRlsContext;
import de.berckemeyer.j25.aks.role.Role;
import de.berckemeyer.j25.aks.role.RoleRepository;
import de.berckemeyer.j25.aks.tenant.Tenant;
import de.berckemeyer.j25.aks.tenant.TenantRepository;
import de.berckemeyer.j25.aks.user.User;
import de.berckemeyer.j25.aks.user.UserRepository;

class TenantUserServiceTest {
    private final TenantUserRepository tenantUserRepository = mock(TenantUserRepository.class);
    private final TenantRepository tenantRepository = mock(TenantRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final RoleRepository roleRepository = mock(RoleRepository.class);
    private final TenantRlsContext tenantRlsContext = mock(TenantRlsContext.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final TenantUserService service = new TenantUserService(
            tenantUserRepository,
            tenantRepository,
            userRepository,
            roleRepository,
            tenantRlsContext,
            passwordEncoder);

    @Test
    void addCreatesUserWithHashedPasswordAndTenantRole() {
            Tenant tenant = new Tenant("tenant-a", "0000 UndefinedLocation");
        Role role = new Role("MEMBER");
        when(tenantRepository.findById(1L)).thenReturn(Optional.of(tenant));
        when(tenantUserRepository.findByTenant_IdAndUser_Email(1L, "new@example.com")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("new@example.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(passwordEncoder.encode("long-enough-password")).thenReturn("bcrypt-hash");
        when(roleRepository.findByName("MEMBER")).thenReturn(Optional.of(role));
        when(tenantUserRepository.save(any(TenantUser.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TenantUserResponse response = service.add(
                1L,
                new CreateTenantUserRequest("new@example.com", "long-enough-password", "member"));

        assertThat(response.email()).isEqualTo("new@example.com");
        assertThat(response.role()).isEqualTo("MEMBER");
        verify(tenantRlsContext).setTenant(1L);
        verify(passwordEncoder).encode("long-enough-password");
    }

    @Test
    void refusesToDemoteTheOnlyTenantAdmin() {
        TenantUser membership = mock(TenantUser.class);
        Role adminRole = new Role("TENANT_ADMIN");
        when(tenantRepository.findByIdForUpdate(1L))
                        .thenReturn(Optional.of(new Tenant("tenant-a", "0000 UndefinedLocation")));
        when(tenantUserRepository.findByTenant_IdAndUser_Id(1L, 2L)).thenReturn(Optional.of(membership));
        when(membership.getRole()).thenReturn(adminRole);
        when(roleRepository.findByName("MEMBER")).thenReturn(Optional.of(new Role("MEMBER")));
        when(tenantUserRepository.countByTenant_IdAndRole_Name(1L, "TENANT_ADMIN")).thenReturn(1L);

        assertThatThrownBy(() -> service.updateRole(1L, 2L, new UpdateTenantUserRoleRequest("MEMBER")))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(error -> ((ResponseStatusException) error).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
    }
}
