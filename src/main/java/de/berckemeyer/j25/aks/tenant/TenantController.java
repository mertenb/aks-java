package de.berckemeyer.j25.aks.tenant;

import java.net.URI;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import de.berckemeyer.j25.aks.tenantuser.CreateTenantUserRequest;
import de.berckemeyer.j25.aks.tenantuser.TenantUserResponse;
import de.berckemeyer.j25.aks.tenantuser.TenantUserService;

@RestController
@RequestMapping("/api/tenants")
public class TenantController {
    private final TenantService tenantService;
    private final TenantUserService tenantUserService;

    public TenantController(TenantService tenantService, TenantUserService tenantUserService) {
        this.tenantService = tenantService;
        this.tenantUserService = tenantUserService;
    }

    @PostMapping
    public ResponseEntity<TenantResponse> create(@RequestBody CreateTenantRequest request) {
        TenantResponse tenant = tenantService.createTenant(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(tenant.id())
                .toUri();
        return ResponseEntity.created(location).body(tenant);
    }

    @GetMapping("/{tenantId}")
    public ResponseEntity<TenantResponse> getById(@PathVariable Long tenantId) {
        return ResponseEntity.ok(tenantService.getById(tenantId));
    }

    @GetMapping("/{tenantId}/users/{userId}")
    public ResponseEntity<TenantUserResponse> getUser(
            @PathVariable Long tenantId,
            @PathVariable Long userId) {
        return ResponseEntity.ok(tenantUserService.getByUserId(tenantId, userId));
    }

    @PostMapping("/{tenantId}/users")
    public ResponseEntity<TenantUserResponse> addUser(
            @PathVariable Long tenantId,
            @RequestBody CreateTenantUserRequest request) {
        TenantUserResponse member = tenantUserService.add(tenantId, request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{userId}")
                .buildAndExpand(member.userId())
                .toUri();
        return ResponseEntity.created(location).body(member);
    }
}
