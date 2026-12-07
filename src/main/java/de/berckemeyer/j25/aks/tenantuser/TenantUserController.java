package de.berckemeyer.j25.aks.tenantuser;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import de.berckemeyer.j25.aks.auth.TenantClaims;

@RestController
@RequestMapping("/api/tenant-users")
public class TenantUserController {
    private final TenantUserService tenantUserService;

    public TenantUserController(TenantUserService tenantUserService) {
        this.tenantUserService = tenantUserService;
    }

    @GetMapping
    public List<TenantUserResponse> getAll(@AuthenticationPrincipal Jwt jwt) {
        return tenantUserService.getAll(TenantClaims.tenantId(jwt));
    }

    @GetMapping("/{userId}")
    public ResponseEntity<TenantUserResponse> getByUserId(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long userId) {
        return ResponseEntity.ok(tenantUserService.getByUserId(TenantClaims.tenantId(jwt), userId));
    }

    @PostMapping
    public ResponseEntity<TenantUserResponse> add(
            @AuthenticationPrincipal Jwt jwt,
            @RequestBody CreateTenantUserRequest request) {
        TenantUserResponse member = tenantUserService.add(TenantClaims.tenantId(jwt), request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{userId}")
                .buildAndExpand(member.userId())
                .toUri();
        return ResponseEntity.created(location).body(member);
    }

    @PutMapping("/{userId}/role")
    public TenantUserResponse updateRole(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long userId,
            @RequestBody UpdateTenantUserRoleRequest request) {
        return tenantUserService.updateRole(TenantClaims.tenantId(jwt), userId, request);
    }
}
