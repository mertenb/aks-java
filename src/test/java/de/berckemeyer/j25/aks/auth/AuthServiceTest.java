package de.berckemeyer.j25.aks.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import de.berckemeyer.j25.aks.AppProperties;
import de.berckemeyer.j25.aks.tenant.Tenant;
import de.berckemeyer.j25.aks.tenantuser.TenantUser;
import de.berckemeyer.j25.aks.tenantuser.TenantUserRepository;
import de.berckemeyer.j25.aks.user.User;
import de.berckemeyer.j25.aks.user.UserRepository;

class AuthServiceTest {
    private final UserRepository userRepository = mock(UserRepository.class);
    private final TenantUserRepository tenantUserRepository = mock(TenantUserRepository.class);
    private final TenantRlsContext tenantRlsContext = mock(TenantRlsContext.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final JwtEncoder jwtEncoder = mock(JwtEncoder.class);
    private final RefreshTokenRepository refreshTokenRepository = mock(RefreshTokenRepository.class);
    private final Jwt encodedJwt = mock(Jwt.class);
    private final AuthService authService = new AuthService(
            userRepository,
            tenantUserRepository,
            tenantRlsContext,
            passwordEncoder,
            jwtEncoder,
            refreshTokenRepository,
            testAppProperties());

    private static AppProperties testAppProperties() {
        return new AppProperties(
                new AppProperties.Jwt(
                        "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
                        "aks-test",
                        Duration.ofMinutes(15),
                        Duration.ofDays(30)),
                new AppProperties.Bootstrap(
                        new AppProperties.Bootstrap.PlatformAdmin("platform@example.com", "admin-password")));
    }

    @BeforeEach
    void setUpEncoder() {
        when(encodedJwt.getTokenValue()).thenReturn("signed-token");
        when(jwtEncoder.encode(any(JwtEncoderParameters.class))).thenReturn(encodedJwt);
        when(refreshTokenRepository.save(any(RefreshToken.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void createsTokenWithoutTenantIdAndReturnsAssignedTenants() {
        User user = new User("person@example.com", "hashed-password");
        user.setId(17L);
        TenantUser membership = mock(TenantUser.class);
        Tenant tenant = mock(Tenant.class);
        when(userRepository.findByEmail("person@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("my-password", "hashed-password")).thenReturn(true);
        when(tenantUserRepository.findAllByUser_IdOrderByTenant_NameAsc(17L)).thenReturn(List.of(membership));
        when(membership.getTenant()).thenReturn(tenant);
        when(tenant.getId()).thenReturn(23L);
        when(tenant.getName()).thenReturn("Example Tenant");

        TokenResponse response = authService.createToken(new LoginRequest(" PERSON@example.com ", "my-password"));

        assertThat(response.accessToken()).isEqualTo("signed-token");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.refreshToken()).isNotBlank();
        assertThat(response.refreshExpiresIn()).isEqualTo(Duration.ofDays(30).toSeconds());
        assertThat(response.tenants()).containsExactly(new TenantInfo(23L, "Example Tenant"));
        verify(tenantRlsContext).setPlatformAdmin();
        verify(jwtEncoder).encode(any(JwtEncoderParameters.class));
    }

    @Test
    void rejectsLoginWhenNonAdminHasNoTenantMembership() {
        User user = new User("person@example.com", "hashed-password");
        user.setId(17L);
        when(userRepository.findByEmail("person@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("my-password", "hashed-password")).thenReturn(true);
        when(tenantUserRepository.findAllByUser_IdOrderByTenant_NameAsc(17L)).thenReturn(List.of());

        assertThatThrownBy(() -> authService.createToken(new LoginRequest("person@example.com", "my-password")))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void platformAdminCanReceiveTokenWithoutTenantMembership() {
        User user = new User("platform@example.com", "hashed-password");
        user.setId(1L);
        user.setPlatformAdmin(true);
        when(userRepository.findByEmail("platform@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("my-password", "hashed-password")).thenReturn(true);
        when(tenantUserRepository.findAllByUser_IdOrderByTenant_NameAsc(1L)).thenReturn(List.of());

        TokenResponse response = authService.createToken(new LoginRequest("platform@example.com", "my-password"));

        assertThat(response.accessToken()).isEqualTo("signed-token");
        assertThat(response.tenants()).isEmpty();
        verify(tenantRlsContext).setPlatformAdmin();
    }
}
