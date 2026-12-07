package de.berckemeyer.j25.aks.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import de.berckemeyer.j25.aks.role.Role;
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
            "aks-test",
            Duration.ofMinutes(15),
            Duration.ofDays(30));

    @BeforeEach
    void setUpEncoder() {
        when(encodedJwt.getTokenValue()).thenReturn("signed-token");
        when(jwtEncoder.encode(any(JwtEncoderParameters.class))).thenReturn(encodedJwt);
        when(refreshTokenRepository.save(any(RefreshToken.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void createsTenantJwtOnlyAfterValidMembership() {
        User user = new User("person@example.com", "hashed-password");
        user.setId(17L);
        TenantUser membership = mock(TenantUser.class);
        when(userRepository.findByEmail("person@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("my-password", "hashed-password")).thenReturn(true);
        when(tenantUserRepository.findByTenant_IdAndUser_Id(23L, 17L)).thenReturn(Optional.of(membership));
        when(membership.getRole()).thenReturn(new Role("TENANT_ADMIN"));

        TokenResponse response = authService.createToken(new LoginRequest(" PERSON@example.com ", "my-password", 23L));

        assertThat(response.accessToken()).isEqualTo("signed-token");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.refreshToken()).isNotBlank();
        assertThat(response.refreshExpiresIn()).isEqualTo(Duration.ofDays(30).toSeconds());
        verify(tenantRlsContext).setTenant(23L);
        verify(jwtEncoder).encode(any(JwtEncoderParameters.class));
    }

    @Test
    void rejectsLoginWhenUserIsNotMemberOfRequestedTenant() {
        User user = new User("person@example.com", "hashed-password");
        user.setId(17L);
        when(userRepository.findByEmail("person@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("my-password", "hashed-password")).thenReturn(true);
        when(tenantUserRepository.findByTenant_IdAndUser_Id(23L, 17L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.createToken(new LoginRequest("person@example.com", "my-password", 23L)))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void onlyPlatformAdminCanReceiveTokenWithoutTenant() {
        User user = new User("platform@example.com", "hashed-password");
        user.setId(1L);
        user.setPlatformAdmin(true);
        when(userRepository.findByEmail("platform@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("my-password", "hashed-password")).thenReturn(true);

        TokenResponse response = authService.createToken(new LoginRequest("platform@example.com", "my-password", null));

        assertThat(response.accessToken()).isEqualTo("signed-token");
        org.mockito.Mockito.verifyNoInteractions(tenantUserRepository, tenantRlsContext);
    }
}
