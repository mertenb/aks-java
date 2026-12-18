package de.berckemeyer.j25.aks.tenant;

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
import de.berckemeyer.j25.aks.tenantuser.TenantUser;
import de.berckemeyer.j25.aks.tenantuser.TenantUserRepository;
import de.berckemeyer.j25.aks.user.User;
import de.berckemeyer.j25.aks.user.UserRepository;

@Service
public class TenantService {
    private final TenantRepository tenantRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final TenantUserRepository tenantUserRepository;
    private final TenantRlsContext tenantRlsContext;
    private final PasswordEncoder passwordEncoder;

    public TenantService(
            TenantRepository tenantRepository,
            UserRepository userRepository,
            RoleRepository roleRepository,
            TenantUserRepository tenantUserRepository,
            TenantRlsContext tenantRlsContext,
            PasswordEncoder passwordEncoder) {
        this.tenantRepository = tenantRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.tenantUserRepository = tenantUserRepository;
        this.tenantRlsContext = tenantRlsContext;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public TenantResponse createTenant(CreateTenantRequest request) {
        String name = required(request.name(), "Tenant name");
        String location = required(request.location(), "Tenant location");
        String email = required(request.adminEmail(), "Admin email").toLowerCase(Locale.ROOT);
        String password = required(request.adminPassword(), "Admin password");
        if (email.length() > 320 || email.chars().anyMatch(Character::isWhitespace)
                || !email.contains("@") || email.startsWith("@") || email.endsWith("@")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Admin email is invalid");
        }
        if (name.length() > 50) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tenant name is too long");
        }
        if (location.length() > 50) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tenant location is too long");
        }
        if (!PasswordPolicy.isValid(password)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Admin password must be 12 or more characters and at most 72 UTF-8 bytes");
        }

        tenantRlsContext.setPlatformAdmin();
        if (tenantRepository.existsByNameAndLocation(name, location)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Tenant name and location already exist");
        }
        if (userRepository.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Admin email already exists");
        }

        Tenant tenant = tenantRepository.save(new Tenant(name, location));
        User admin = userRepository.save(new User(email, passwordEncoder.encode(password)));
        Role adminRole = roleRepository.findByName("TENANT_ADMIN")
                .orElseThrow(() -> new IllegalStateException("TENANT_ADMIN role is missing"));
        tenantUserRepository.save(new TenantUser(tenant, admin, adminRole));
        return new TenantResponse(
                tenant.getId(),
                tenant.getName(),
                tenant.getLocation(),
                admin.getId(),
                admin.getEmail());
    }

    @Transactional(readOnly = true)
    public TenantResponse getById(Long tenantId) {
        tenantRlsContext.setPlatformAdmin();
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tenant not found"));
        TenantUser admin = tenantUserRepository.findAllByTenant_IdOrderByUser_EmailAsc(tenantId).stream()
                .filter(membership -> "TENANT_ADMIN".equals(membership.getRole().getName()))
                .findFirst()
                .orElse(null);
        return new TenantResponse(
                tenant.getId(),
                tenant.getName(),
                tenant.getLocation(),
                admin == null ? null : admin.getUser().getId(),
                admin == null ? null : admin.getUser().getEmail());
    }

    private static String required(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, label + " is required");
        }
        return value.trim();
    }
}
