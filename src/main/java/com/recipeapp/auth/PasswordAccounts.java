package com.recipeapp.auth;

import com.recipeapp.exception.DatabaseException;
import com.recipeapp.model.Role;
import com.recipeapp.model.User;
import com.recipeapp.repository.jdbc.JdbcAccountRepository;
import com.recipeapp.repository.jdbc.JdbcAccountRepository.Credential;
import com.recipeapp.repository.jdbc.JdbcAccountRepository.SignInAccount;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

public final class PasswordAccounts {
    private static final int ITERATIONS = 600_000;
    private static final int SALT_BYTES = 16;
    private static final int HASH_BYTES = 32;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Credential DUMMY = new Credential(new byte[SALT_BYTES], new byte[HASH_BYTES], ITERATIONS);

    private final JdbcAccountRepository accounts;

    public PasswordAccounts(JdbcAccountRepository accounts) {
        this.accounts = accounts;
    }

    public User register(String name, String email, char[] password) {
        String normalizedEmail = normalizeEmail(email);
        String displayName = displayName(name);
        validatePassword(password);
        User user = new User(UUID.randomUUID().toString(), displayName, normalizedEmail, Role.USER, true, null, null);
        user.validate();

        Credential credential = newCredential(password);
        try {
            return accounts.create(user, credential);
        } catch (DatabaseException failure) {
            if (failure.getCause() instanceof SQLException sql && sql.getErrorCode() == 1062) {
                throw new DuplicateEmailException();
            }
            throw failure;
        } finally {
            Arrays.fill(credential.passwordHash(), (byte) 0);
        }
    }

    public boolean provisionLegacyAccount(String id, char[] password) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Enter the legacy user ID");
        }
        validatePassword(password);
        Credential credential = newCredential(password);
        try {
            return accounts.provisionLegacyCredential(id, credential);
        } finally {
            Arrays.fill(credential.passwordHash(), (byte) 0);
        }
    }

    public boolean resetAdminPassword(String email, char[] password) {
        String normalizedEmail = normalizeEmail(email);
        validatePassword(password);
        Credential credential = newCredential(password);
        try {
            return accounts.replaceAdminCredential(normalizedEmail, credential);
        } finally {
            Arrays.fill(credential.passwordHash(), (byte) 0);
        }
    }

    public Optional<User> signIn(String email, char[] password) {
        if (password.length == 0 || password.length > 128) {
            return Optional.empty();
        }
        Optional<SignInAccount> account = accounts.findForSignIn(normalizeEmail(email));
        Credential credential = account.map(SignInAccount::credential).orElse(DUMMY);
        byte[] hash = derive(password, credential.salt(), credential.iterations());
        try {
            boolean matches = MessageDigest.isEqual(credential.passwordHash(), hash);
            return matches ? account.map(SignInAccount::user).filter(User::isActive) : Optional.empty();
        } finally {
            Arrays.fill(hash, (byte) 0);
            if (credential != DUMMY) {
                Arrays.fill(credential.passwordHash(), (byte) 0);
            }
        }
    }

    public static String normalizeEmail(String email) {
        String normalized = email.strip().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty() || normalized.length() > 320) {
            throw new IllegalArgumentException("Enter a valid email address");
        }
        return normalized;
    }

    public static String displayName(String value) {
        String name = value.strip();
        if (name.isEmpty() || name.length() > 120) {
            throw new IllegalArgumentException("Use 1 to 120 characters for your display name");
        }
        return name;
    }

    private static void validatePassword(char[] password) {
        if (password.length < 6 || password.length > 128) {
            throw new IllegalArgumentException("Use 6 to 128 characters for your password");
        }
    }

    private static Credential newCredential(char[] password) {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        return new Credential(salt, derive(password, salt, ITERATIONS), ITERATIONS);
    }

    private static byte[] derive(char[] password, byte[] salt, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, HASH_BYTES * Byte.SIZE);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException failure) {
            throw new IllegalStateException("Password verification is unavailable", failure);
        } finally {
            spec.clearPassword();
        }
    }

    public static final class DuplicateEmailException extends RuntimeException {
        private DuplicateEmailException() {
            super("An account already exists for that email address");
        }
    }
}
