package de.berckemeyer.j25.aks.auth;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import de.berckemeyer.j25.aks.tenant.CreateTenantRequest;
import de.berckemeyer.j25.aks.tenant.TenantResponse;
import de.berckemeyer.j25.aks.tenant.TenantService;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;
    private final TenantService tenantService;

    public AuthController(AuthService authService, TenantService tenantService) {
        this.authService = authService;
        this.tenantService = tenantService;
    }

    @PostMapping("/register")
    public ResponseEntity<TenantResponse> register(@RequestBody RegisterRequest request) {
        TenantResponse tenant = tenantService.createTenant(
                new CreateTenantRequest(
                        request.tenantName(),
                        request.tenantLocation(),
                        request.email(),
                        request.password()));
        return ResponseEntity.status(HttpStatus.CREATED).body(tenant);
    }

    @PostMapping("/token")
    public ResponseEntity<TokenResponse> createToken(@RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.createToken(request));
    }

    @PostMapping("/select-tenant")
    public ResponseEntity<TenantTokenResponse> selectTenant(
            @AuthenticationPrincipal Jwt jwt,
            @RequestBody SelectTenantRequest request) {
        return ResponseEntity.ok(authService.selectTenant(jwt, request));
    }

    @PostMapping("/refresh")
    public ResponseEntity<TokenResponse> refreshToken(@RequestBody RefreshRequest request) {
        return ResponseEntity.ok(authService.refreshToken(request));
    }
}
