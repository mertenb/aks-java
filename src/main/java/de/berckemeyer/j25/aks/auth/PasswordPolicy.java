package de.berckemeyer.j25.aks.auth;

import java.nio.charset.StandardCharsets;

public final class PasswordPolicy {
    private static final int MIN_LENGTH = 12;
    private static final int MAX_BCRYPT_BYTES = 72;

    private PasswordPolicy() {
    }

    public static boolean isValid(String password) {
        return password != null
                && password.length() >= MIN_LENGTH
                && password.getBytes(StandardCharsets.UTF_8).length <= MAX_BCRYPT_BYTES;
    }
}
