package de.berckemeyer.j25.aks.auth;

import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import de.berckemeyer.j25.aks.user.User;
import de.berckemeyer.j25.aks.user.UserRepository;

@Component
public class PlatformAdminBootstrap implements ApplicationRunner {
    private static final Logger logger = LoggerFactory.getLogger(PlatformAdminBootstrap.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;

    public PlatformAdminBootstrap(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.bootstrap.platform-admin.email:}") String email,
            @Value("${app.bootstrap.platform-admin.password:}") String password) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isBlank() && password.isBlank()) {
            return;
        }
        if (email.isBlank() || password.isBlank()) {
            throw new IllegalStateException("Set both PLATFORM_ADMIN_EMAIL and PLATFORM_ADMIN_PASSWORD to bootstrap");
        }
        if (!PasswordPolicy.isValid(password)) {
            throw new IllegalStateException("PLATFORM_ADMIN_PASSWORD must be 12 or more characters and at most 72 UTF-8 bytes");
        }

        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        if (normalizedEmail.length() > 320 || normalizedEmail.chars().anyMatch(Character::isWhitespace)
                || !normalizedEmail.contains("@") || normalizedEmail.startsWith("@") || normalizedEmail.endsWith("@")) {
            throw new IllegalStateException("PLATFORM_ADMIN_EMAIL is invalid");
        }
        User user = userRepository.findByEmail(normalizedEmail).orElse(null);
        if (user == null) {
            User platformAdmin = new User(normalizedEmail, passwordEncoder.encode(password));
            platformAdmin.setPlatformAdmin(true);
            userRepository.save(platformAdmin);
            logger.info("Created platform admin account for {}", normalizedEmail);
        } else if (!user.isPlatformAdmin()) {
            throw new IllegalStateException("The configured platform-admin email belongs to a non-admin user");
        }
    }
}
