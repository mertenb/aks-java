package de.berckemeyer.j25.aks.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.berckemeyer.j25.aks.tenantuser.TenantUser;
import de.berckemeyer.j25.aks.tenantuser.TenantUserRepository;
import de.berckemeyer.j25.aks.user.User;
import de.berckemeyer.j25.aks.user.UserRepository;

@Service
public class AuthService {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final TenantUserRepository tenantUserRepository;
    private final TenantRlsContext tenantRlsContext;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final RefreshTokenRepository refreshTokenRepository;
    private final String issuer;
    private final Duration tokenLifetime;
    private final Duration refreshTokenLifetime;

    public AuthService(
            UserRepository userRepository,
            TenantUserRepository tenantUserRepository,
            TenantRlsContext tenantRlsContext,
            PasswordEncoder passwordEncoder,
            JwtEncoder jwtEncoder,
            RefreshTokenRepository refreshTokenRepository,
            @Value("${app.jwt.issuer}") String issuer,
            @Value("${app.jwt.expiration:PT15M}") Duration tokenLifetime,
            @Value("${app.jwt.refresh-expiration:P30D}") Duration refreshTokenLifetime) {
        this.userRepository = userRepository;
        this.tenantUserRepository = tenantUserRepository;
        this.tenantRlsContext = tenantRlsContext;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.refreshTokenRepository = refreshTokenRepository;
        this.issuer = issuer;
        this.tokenLifetime = tokenLifetime;
        this.refreshTokenLifetime = refreshTokenLifetime;
    }

    @Transactional
    public TokenResponse createToken(LoginRequest request) {
        if (request.email() == null || request.password() == null) {
            throw invalidCredentials();
        }

        String email = request.email().trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmail(email)
                .filter(candidate -> passwordEncoder.matches(request.password(), candidate.getPasswordHash()))
                .orElseThrow(AuthService::invalidCredentials);

        if (request.tenantId() == null) {
            if (!user.isPlatformAdmin()) {
                throw invalidCredentials();
            }
            return createToken(user, null, List.of());
        }

        tenantRlsContext.setTenant(request.tenantId());
        TenantUser membership = tenantUserRepository
                .findByTenant_IdAndUser_Id(request.tenantId(), user.getId())
                .orElseThrow(AuthService::invalidCredentials);
        return createToken(user, request.tenantId(), List.of(membership.getRole().getName()));
    }

    @Transactional
    public TokenResponse refreshToken(RefreshRequest request) {
        if (request.refreshToken() == null || request.refreshToken().isBlank()) {
            throw invalidCredentials();
        }

        Instant now = Instant.now();
        RefreshToken storedToken = refreshTokenRepository
                .findValidTokenForUpdate(hashToken(request.refreshToken()), now)
                .orElseThrow(AuthService::invalidCredentials);
        User user = userRepository.findById(storedToken.getUserId())
                .orElseThrow(AuthService::invalidCredentials);

        List<String> roles = List.of();
        if (storedToken.getTenantId() == null) {
            if (!user.isPlatformAdmin()) {
                throw invalidCredentials();
            }
        } else {
            tenantRlsContext.setTenant(storedToken.getTenantId());
            TenantUser membership = tenantUserRepository
                    .findByTenant_IdAndUser_Id(storedToken.getTenantId(), user.getId())
                    .orElseThrow(AuthService::invalidCredentials);
            roles = List.of(membership.getRole().getName());
        }

        refreshTokenRepository.delete(storedToken);
        return createToken(user, storedToken.getTenantId(), roles);
    }

    private TokenResponse createToken(User user, Long tenantId, List<String> roles) {
        Instant issuedAt = Instant.now();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(user.getId().toString())
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plus(tokenLifetime))
                .claim("roles", roles)
                .claim("platform_admin", user.isPlatformAdmin());
        if (tenantId != null) {
            claims.claim("tenant_id", tenantId);
        }
        String token = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(),
                claims.build())).getTokenValue();
        String refreshToken = createRefreshToken();
        refreshTokenRepository.save(new RefreshToken(
                hashToken(refreshToken),
                user.getId(),
                tenantId,
                issuedAt.plus(refreshTokenLifetime)));
        return new TokenResponse(
                token,
                "Bearer",
                tokenLifetime.toSeconds(),
                refreshToken,
                refreshTokenLifetime.toSeconds());
    }

    private static String createRefreshToken() {
        byte[] tokenBytes = new byte[32];
        SECURE_RANDOM.nextBytes(tokenBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
    }

    private static String hashToken(String token) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    private static BadCredentialsException invalidCredentials() {
        return new BadCredentialsException("Invalid email, password or tenant");
    }
}
