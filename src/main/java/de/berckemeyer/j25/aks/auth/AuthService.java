package de.berckemeyer.j25.aks.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.berckemeyer.j25.aks.AppProperties;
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

    private final AppProperties.Jwt jwtProps;

    public AuthService(
            UserRepository userRepository,
            TenantUserRepository tenantUserRepository,
            TenantRlsContext tenantRlsContext,
            PasswordEncoder passwordEncoder,
            JwtEncoder jwtEncoder,
            RefreshTokenRepository refreshTokenRepository,
            AppProperties appProperties) {
        this.jwtProps = appProperties.jwt();
        this.userRepository = userRepository;
        this.tenantUserRepository = tenantUserRepository;
        this.tenantRlsContext = tenantRlsContext;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.refreshTokenRepository = refreshTokenRepository;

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

        List<TenantUser> memberships = findMemberships(user);
        if (!user.isPlatformAdmin() && memberships.isEmpty()) {
            throw invalidCredentials();
        }

        return withTenants(createToken(user, null, List.of()), memberships);
    }

    @Transactional
    public TenantTokenResponse selectTenant(Jwt initialToken, SelectTenantRequest request) {
        if (request == null || request.tenantId() == null || initialToken.getClaim("tenant_id") != null) {
            throw invalidCredentials();
        }

        Long userId;
        try {
            userId = Long.valueOf(initialToken.getSubject());
        } catch (NumberFormatException exception) {
            throw invalidCredentials();
        }

        User user = userRepository.findById(userId)
                .orElseThrow(AuthService::invalidCredentials);
        List<TenantUser> memberships = findMemberships(user);
        TenantUser membership = memberships.stream()
                .filter(candidate -> candidate.getTenant().getId().equals(request.tenantId()))
                .findFirst()
                .orElseThrow(AuthService::invalidCredentials);

        TokenResponse token = createToken(
                user,
                request.tenantId(),
                List.of(membership.getRole().getName()));
        return new TenantTokenResponse(
                token.accessToken(),
                token.tokenType(),
                token.expiresIn(),
                token.refreshToken(),
                token.refreshExpiresIn());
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

        List<TenantUser> memberships = findMemberships(user);
        if (!user.isPlatformAdmin() && memberships.isEmpty()) {
            throw invalidCredentials();
        }

        List<String> roles = List.of();
        if (storedToken.getTenantId() != null) {
            TenantUser membership = memberships.stream()
                    .filter(candidate -> candidate.getTenant().getId().equals(storedToken.getTenantId()))
                    .findFirst()
                    .orElseThrow(AuthService::invalidCredentials);
            roles = List.of(membership.getRole().getName());
        }
        refreshTokenRepository.delete(storedToken);
        return withTenants(createToken(user, storedToken.getTenantId(), roles), memberships);
    }

    private List<TenantUser> findMemberships(User user) {
        tenantRlsContext.setPlatformAdmin();
        return tenantUserRepository.findAllByUser_IdOrderByTenant_NameAscTenant_LocationAsc(user.getId());
    }

    private static List<TenantInfo> tenantInfos(List<TenantUser> memberships) {
        return memberships.stream()
                .map(membership -> new TenantInfo(
                        membership.getTenant().getId(),
                        membership.getTenant().getName(),
                        membership.getTenant().getLocation()))
                .toList();
    }

    private static TokenResponse withTenants(TokenResponse token, List<TenantUser> memberships) {
        return new TokenResponse(
                token.accessToken(),
                token.tokenType(),
                token.expiresIn(),
                token.refreshToken(),
                token.refreshExpiresIn(),
                tenantInfos(memberships));
    }

    private TokenResponse createToken(User user, Long tenantId, List<String> roles) {
        Instant issuedAt = Instant.now();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(jwtProps.issuer())
                .subject(user.getId().toString())
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plus(jwtProps.expiration()))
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
                issuedAt.plus(jwtProps.refreshExpiration())));
        return new TokenResponse(
                token,
                "Bearer",
                jwtProps.expiration().toSeconds(),
                refreshToken,
                jwtProps.refreshExpiration().toSeconds(),
                List.of());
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
