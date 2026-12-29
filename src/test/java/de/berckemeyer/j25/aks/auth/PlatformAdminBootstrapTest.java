package de.berckemeyer.j25.aks.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.boot.ApplicationArguments;
import org.springframework.security.crypto.password.PasswordEncoder;

import de.berckemeyer.j25.aks.user.User;
import de.berckemeyer.j25.aks.user.UserRepository;

class PlatformAdminBootstrapTest {
    private static final String EMAIL = "platform@example.com";
    private static final String PASSWORD = "long-enough-password";

    private final UserRepository userRepository = mock(UserRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final ApplicationArguments arguments = mock(ApplicationArguments.class);

    @Test
    void requiresEmailAndPassword() {
        PlatformAdminBootstrap missingEmail = bootstrap(" ", PASSWORD);
        PlatformAdminBootstrap missingPassword = bootstrap(EMAIL, " ");

        assertThatThrownBy(() -> missingEmail.run(arguments))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("PLATFORM_ADMIN_EMAIL and PLATFORM_ADMIN_PASSWORD");
        assertThatThrownBy(() -> missingPassword.run(arguments))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("PLATFORM_ADMIN_EMAIL and PLATFORM_ADMIN_PASSWORD");

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void createsPlatformAdminWhenNoneExists() {
        when(userRepository.findAll()).thenReturn(List.of());
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());
        when(passwordEncoder.encode(PASSWORD)).thenReturn("bcrypt-hash");

        bootstrap("  PLATFORM@EXAMPLE.COM ", PASSWORD).run(arguments);

        var savedUser = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(savedUser.capture());
        assertThat(savedUser.getValue().getEmail()).isEqualTo(EMAIL);
        assertThat(savedUser.getValue().getPasswordHash()).isEqualTo("bcrypt-hash");
        assertThat(savedUser.getValue().isPlatformAdmin()).isTrue();
        verify(passwordEncoder).encode(PASSWORD);
    }

    @Test
    void doesNotCreateAnotherPlatformAdmin() {
        User existingAdmin = new User("existing@example.com", "existing-hash");
        existingAdmin.setPlatformAdmin(true);
        when(userRepository.findAll()).thenReturn(List.of(existingAdmin));

        bootstrap(EMAIL, PASSWORD).run(arguments);

        verify(userRepository, never()).save(any(User.class));
        verify(userRepository, never()).findByEmail(any(String.class));
    }

    @Test
    void rejectsConfiguredEmailThatBelongsToNonAdmin() {
        when(userRepository.findAll()).thenReturn(List.of());
        when(userRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(new User(EMAIL, "existing-hash")));

        assertThatThrownBy(() -> bootstrap(EMAIL, PASSWORD).run(arguments))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("belongs to a non-admin user");

        verify(userRepository, never()).save(any(User.class));
    }

    private PlatformAdminBootstrap bootstrap(String email, String password) {
        return new PlatformAdminBootstrap(userRepository, passwordEncoder, email, password);
    }
}
