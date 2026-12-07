package de.berckemeyer.j25.aks.tenantuser;

import java.util.List;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import de.berckemeyer.j25.aks.auth.TenantRlsContext;
import de.berckemeyer.j25.aks.auth.PasswordPolicy;
import de.berckemeyer.j25.aks.role.Role;
import de.berckemeyer.j25.aks.role.RoleRepository;
import de.berckemeyer.j25.aks.tenant.Tenant;
import de.berckemeyer.j25.aks.tenant.TenantRepository;
import de.berckemeyer.j25.aks.user.User;
import de.berckemeyer.j25.aks.user.UserRepository;

@Service
public class TenantUserService {
    private final TenantUserRepository tenantUserRepository;
    private final TenantRepository tenantRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final TenantRlsContext tenantRlsContext;
    private final PasswordEncoder passwordEncoder;

    public TenantUserService(
            TenantUserRepository tenantUserRepository,
            TenantRepository tenantRepository,
            UserRepository userRepository,
            RoleRepository roleRepository,
            TenantRlsContext tenantRlsContext,
            PasswordEncoder passwordEncoder) {
        this.tenantUserRepository = tenantUserRepository;
        this.tenantRepository = tenantRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.tenantRlsContext = tenantRlsContext;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<TenantUserResponse> getAll(Long tenantId) {
        tenantRlsContext.setTenant(tenantId);
        return tenantUserRepository.findAllByTenant_IdOrderByUser_EmailAsc(tenantId).stream()
                .map(TenantUserService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public TenantUserResponse getByUserId(Long tenantId, Long userId) {
        tenantRlsContext.setTenant(tenantId);
        return tenantUserRepository.findByTenant_IdAndUser_Id(tenantId, userId)
                .map(TenantUserService::toResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @Transactional
    public TenantUserResponse add(Long tenantId, CreateTenantUserRequest request) {
        tenantRlsContext.setTenant(tenantId);
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tenant not found"));
        String email = required(request.email(), "Email").toLowerCase(Locale.ROOT);
        if (tenantUserRepository.findByTenant_IdAndUser_Email(tenantId, email).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "User is already a member of this tenant");
        }

        if (email.length() > 320 || email.chars().anyMatch(Character::isWhitespace)
                || !email.contains("@") || email.startsWith("@") || email.endsWith("@")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email is invalid");
        }
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            user = createUser(email, request.password());
        } else if (request.password() != null && !request.password().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Do not send a password for an existing user");
        }
        Role role = findTenantRole(request.role());
        return toResponse(tenantUserRepository.save(new TenantUser(tenant, user, role)));
    }

    @Transactional
    public TenantUserResponse updateRole(Long tenantId, Long userId, UpdateTenantUserRoleRequest request) {
        tenantRlsContext.setTenant(tenantId);
        tenantRepository.findByIdForUpdate(tenantId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tenant not found"));
        TenantUser membership = tenantUserRepository.findByTenant_IdAndUser_Id(tenantId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tenant member not found"));
        Role newRole = findTenantRole(request.role());
        if ("TENANT_ADMIN".equals(membership.getRole().getName())
                && "MEMBER".equals(newRole.getName())
                && tenantUserRepository.countByTenant_IdAndRole_Name(tenantId, "TENANT_ADMIN") <= 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A tenant must retain at least one administrator");
        }
        membership.setRole(newRole);
        return toResponse(tenantUserRepository.save(membership));
    }

    private User createUser(String email, String rawPassword) {
        String password = required(rawPassword, "Password");
        if (!PasswordPolicy.isValid(password)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Password must be 12 or more characters and at most 72 UTF-8 bytes");
        }
        return userRepository.save(new User(email, passwordEncoder.encode(password)));
    }

    private Role findTenantRole(String roleName) {
        String normalizedRole = required(roleName, "Role").toUpperCase(Locale.ROOT);
        if (!"TENANT_ADMIN".equals(normalizedRole) && !"MEMBER".equals(normalizedRole)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Role must be TENANT_ADMIN or MEMBER");
        }
        return roleRepository.findByName(normalizedRole)
                .orElseThrow(() -> new IllegalStateException("Configured tenant role is missing: " + normalizedRole));
    }

    private static String required(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, label + " is required");
        }
        return value.trim();
    }

    private static TenantUserResponse toResponse(TenantUser membership) {
        return new TenantUserResponse(
                membership.getUser().getId(),
                membership.getUser().getEmail(),
                membership.getRole().getName());
    }
}
