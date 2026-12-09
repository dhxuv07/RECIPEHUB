package com.recipeapp.bootstrap;

import com.recipeapp.auth.PasswordAccounts;
import com.recipeapp.repository.jdbc.JdbcAccountRepository;
import com.recipeapp.repository.jdbc.MySqlDataSource;

import java.io.Console;
import java.util.Arrays;

/** Gives an active legacy user its first local credential after operator identity verification. */
public final class MySqlLegacyCredentialBootstrap {
    private MySqlLegacyCredentialBootstrap() {
    }

    public static void main(String[] args) {
        Console console = System.console();
        if (args.length != 1 || console == null) {
            System.err.println("Run MySqlLegacyCredentialBootstrap <user-id> in an interactive terminal.");
            System.exit(2);
            return;
        }

        int exitCode = provision(console, args[0]);
        if (exitCode != 0) {
            System.exit(exitCode);
        }
    }

    private static int provision(Console console, String id) {
        char[] password = null;
        char[] confirmation = null;
        try {
            password = console.readPassword("New MySQL password: ");
            confirmation = console.readPassword("Enter it again: ");
            if (password == null || !Arrays.equals(password, confirmation)) {
                System.err.println("Password entries must match");
                return 1;
            }
            var accounts = new PasswordAccounts(new JdbcAccountRepository(MySqlDataSource.fromEnvironment()));
            if (!accounts.provisionLegacyAccount(id, password)) {
                System.err.println("An active user without a local password is required");
                return 1;
            }
            System.out.println("Local credential provisioned");
            return 0;
        } catch (IllegalArgumentException invalid) {
            System.err.println(invalid.getMessage());
            return 1;
        } catch (RuntimeException failure) {
            System.err.println("Could not provision the local credential. Check the MySQL configuration.");
            return 1;
        } finally {
            if (password != null) {
                Arrays.fill(password, '\0');
            }
            if (confirmation != null) {
                Arrays.fill(confirmation, '\0');
            }
        }
    }
}
