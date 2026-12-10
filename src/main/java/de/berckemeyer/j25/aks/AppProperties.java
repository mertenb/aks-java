package de.berckemeyer.j25.aks;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Validated
@ConfigurationProperties(prefix = "app")
public record AppProperties(
    @Valid @NotNull Jwt jwt,
    @Valid @NotNull Bootstrap bootstrap
) {
    public record Jwt(
        @NotBlank(message = "JWT_SECRET darf nicht leer sein")
        @Size(min = 32, message = "JWT_SECRET muss mindestens 32 Zeichen lang sein")
        String secret,

        @NotBlank
        String issuer,

        @NotNull
        Duration expiration,

        @NotNull
        Duration refreshExpiration // als Duration funktioniert P30D direkt mit Instant.plus()
    ) {}

    public record Bootstrap(
        @Valid @NotNull PlatformAdmin platformAdmin
    ) {
        public record PlatformAdmin(
            @Email
            String email,
            String password
        ) {}
    }
}