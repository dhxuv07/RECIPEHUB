package com.recipeapp.bootstrap;

import com.recipeapp.auth.PasswordAccounts;
import com.recipeapp.repository.jdbc.JdbcAccountRepository;
import com.recipeapp.repository.jdbc.MySqlDataSource;

import java.util.Arrays;

/** Operator command for promoting an account or replacing an administrator's local credential. */
public final class MySqlAdminBootstrap {
    private MySqlAdminBootstrap() {
    }

    public static void main(String[] args) {
        if (args.length == 2 && "--set-password".equals(args[0])) {
            int status = setPassword(args[1]);
            if (status != 0) {
                System.exit(status);
            }
            return;
        }
        if (args.length != 1) {
            System.err.println("Usage: MySqlAdminBootstrap <registered email>");
            System.err.println("       MySqlAdminBootstrap --set-password <administrator email>");
            System.exit(2);
            return;
        }
        try {
            var accounts = new JdbcAccountRepository(MySqlDataSource.fromEnvironment());
            if (!accounts.promoteRegisteredAccount(PasswordAccounts.normalizeEmail(args[0]))) {
                System.err.println("An active registered account is required");
                System.exit(1);
            }
            System.out.println("MySQL administrator provisioned");
        } catch (RuntimeException failure) {
            System.err.println("Could not provision the MySQL administrator. Check the database and account settings.");
            System.exit(1);
        }
    }

    private static int setPassword(String email) {
        var console = System.console();
        if (console == null || !console.isTerminal()) {
            System.err.println("Set an administrator password from an interactive terminal.");
            return 2;
        }
        char[] password = null;
        char[] confirmation = null;
        try {
            password = console.readPassword("New administrator password: ");
            confirmation = console.readPassword("Enter it again: ");
            if (password == null || !Arrays.equals(password, confirmation)) {
                System.err.println("Password entries must match.");
                return 1;
            }
            var accounts = new PasswordAccounts(new JdbcAccountRepository(MySqlDataSource.fromEnvironment()));
            if (!accounts.resetAdminPassword(email, password)) {
                System.err.println("An active administrator with a local credential is required.");
                return 1;
            }
            System.out.println("Administrator password updated.");
            return 0;
        } catch (IllegalArgumentException invalid) {
            System.err.println(invalid.getMessage());
            return 1;
        } catch (RuntimeException failure) {
            System.err.println("Could not update the administrator password. Check the database configuration.");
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
