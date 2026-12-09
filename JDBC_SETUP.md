# MySQL 8 JDBC foundation

The direct JDBC repositories use MySQL 8. Tomcat uses MySQL for accounts, recipes, moderation, Discover, cooking notes, ratings, platform statistics, and activity. Apply both V001 and V002 before starting the application.

## JDBC repository behavior

| Repository | MySQL behavior |
| --- | --- |
| Users | Preserves string IDs and role values. Uses exact repository email lookup and a unique email constraint. |
| Recipes | Filters by author, category, or status and uses case-insensitive literal title matching. Writes each recipe and its ordered ingredients and instructions atomically, then reads them from one ordered result set. |
| Comments | Lists comments by recipe or user, counts by recipe, and enforces recipe and user references. Updates retain the original creation time. |
| Ratings | Enforces one rating per recipe and user. Updates retain the stored ID and creation time. The average is zero for an unrated recipe. |
| Activity logs | Keeps actor IDs as text and supports user and action filters. Sorts newest first and breaks timestamp ties by ID. A zero limit returns an empty list. |
| Settings | Enforces one row per key, retains the string ID, and preserves nullable description and actor fields. |

Single-record misses return `Optional.empty()`, list misses return an empty list, and deleting a missing ID is idempotent. Updates to missing rows and SQL failures raise `DatabaseException`. The JDBC exception is retained as the cause, including its SQL state. Lists use stable ID order unless a time sort is part of the interface.

JDBC creates retain supplied timestamps and fill missing values. Updates refresh `updated_at` and preserve any existing `created_at`. The JDBC layer binds and reads UTC values explicitly in MySQL `DATETIME(6)` columns. Sub-microsecond Java values are truncated before writes.

## Schema and import notes

- InnoDB enforces the foreign keys and supports atomic recipe and child writes. Recipe reads order the combined ingredient and instruction rows by kind and position. The position starts at zero.
- String IDs use case-sensitive `utf8mb4_0900_bin` equality, as do emails, setting keys, category filters, role values, and moderation states. IDs and actor IDs allow 255 characters. Rating IDs allow 511 characters for a recipe/user composite. Email allows 320 characters, and category and setting keys allow 255. Check these limits before importing legacy values.
- Deleting a recipe cascades to ingredients, instructions, comments, and ratings. User deletion is restricted while those references exist. Activity logs and settings retain actor IDs as strings independently of user records.
- Updates use a locking read and prepared update in the same transaction. A missing row raises `DatabaseException` even with affected-row counting enabled. Rating updates lock the recipe/user pair and preserve the stored ID and creation time.

## Apply the migration

Provision an empty database on MySQL 8.0.17 or later and give its account DDL and DML privileges on that database. This example prompts for the MySQL account password.

```powershell
mysql --protocol=TCP --host=127.0.0.1 --port=3306 --user=recipe_it --password --ssl-mode=REQUIRED --database=recipe_mysql_dev --execute="source src/main/resources/db/migration/V001__initial_schema.sql"
```

Run from the project root. The MySQL client applies the versioned file to the selected database. MySQL commits DDL independently. If a statement fails, inspect the objects already created before retrying on an empty database.

## Run the repository integration suite

Create a separate empty database such as `recipe_phase3a_it`. Leave it empty when starting the tests. The test account needs DDL and DML privileges only on this database. Set credentials in the test shell.

```powershell
$env:RECIPE_DB_URL = 'jdbc:mysql://127.0.0.1:3306/recipe_phase3a_it?sslMode=REQUIRED&useAffectedRows=true'
$env:RECIPE_DB_USER = 'recipe_it'
$env:RECIPE_DB_PASSWORD = Read-Host 'MySQL test password' -MaskInput
mvn -B clean verify
mvn -B '-Dtest=JdbcRepositoriesIT' test
```

`MySqlDataSource.fromEnvironment()` supplies a `DataSource`. The normal verification lifecycle runs the unit tests. The explicit integration command acquires a per-database test lock, checks that the database contains no tables, applies V001 before each test, and drops the suite tables afterward.

The suite covers all six repositories, SQL constraints, ordered child reads, rollback on recipe create and update, and UTC microsecond precision beyond 2038. The rating test rejects a duplicate recipe/user pair and then updates the existing score from 2 to 5 while keeping its original ID and creation time.

## Configure Tomcat for MySQL

Apply V001 to an empty development database, then apply `V002__user_credentials.sql` with the same MySQL client command. For an existing V001 database, apply only V002. It adds one credential row per registered user using a foreign key to the existing users table.

Set `RECIPE_DB_URL`, `RECIPE_DB_USER`, and `RECIPE_DB_PASSWORD` in the shell that launches Tomcat. Use a development database with both migrations applied for the running WAR and a separate empty database for the integration suite.

Open the application registration page at `/recipe-sharing-platform/register.jsp`. A public signup creates a regular user. The account and salted PBKDF2-HMAC-SHA256 credential are written in one transaction. Existing V001 users keep their records and need explicitly provisioned credentials before they can sign in.

### Provision the first administrator

Register the intended administrator through the normal form. From an operator shell with the same MySQL environment, promote that account using the exploded WAR from the Maven build.

```powershell
$warInf = (Resolve-Path -LiteralPath target/recipe-sharing-platform/WEB-INF).ProviderPath
java -cp "$warInf/classes;$warInf/lib/*" com.recipeapp.bootstrap.MySqlAdminBootstrap admin@example.test
```

This command requires database credentials and an existing active MySQL account. An administrator signs in from the same login page as a regular user and lands on `/recipe-sharing-platform/admin/dashboard.jsp`.

An operator can replace the password for an active administrator who already has a local credential. Run the next command from an interactive terminal with the same MySQL environment. It prompts for the new password twice with input hidden.

```powershell
java -cp "$warInf/classes;$warInf/lib/*" com.recipeapp.bootstrap.MySqlAdminBootstrap --set-password admin@example.test
```

## Import an existing legacy JSON snapshot

The standalone importer reads a version 1 JSON snapshot previously exported from Firestore and copies its six collections into a separate MySQL database. Keep the snapshot outside the repository in a directory restricted to the migration operator because it can contain account emails and application content.

Build the WAR and set the classpath from the exploded WAR. Use the project ID stored in the snapshot.

```powershell
mvn -B clean verify
$warInf = (Resolve-Path -LiteralPath 'target/recipe-sharing-platform/WEB-INF').ProviderPath
$appClassPath = "$warInf/classes;$warInf/lib/*"
$sourceProject = '<project-id-from-snapshot>'
$snapshot = 'C:\private\recipe-snapshot.json'
```

Apply V001 and V002 to a new, empty InnoDB schema such as `recipe_mysql_import`. Point the MySQL environment variables at that schema. Check the snapshot before committing. The check performs the same inserts as apply, then rolls back the transaction.

```powershell
$database = 'recipe_mysql_import'
$env:RECIPE_DB_URL = "jdbc:mysql://127.0.0.1:3306/${database}?sslMode=REQUIRED"
$env:RECIPE_DB_USER = 'recipe_app'
$env:RECIPE_DB_PASSWORD = Read-Host 'MySQL migration password' -MaskInput

java -cp $appClassPath com.recipeapp.migration.LegacyDataMigration check $sourceProject $snapshot $database
if ($LASTEXITCODE -ne 0) { throw 'Import check failed.' }
java -cp $appClassPath com.recipeapp.migration.LegacyDataMigration apply $sourceProject $snapshot $database
```

- The importer preserves document IDs, recipe child order, relationships, roles, active flags, and moderation states. It stores UTC timestamps at MySQL's microsecond precision and normalizes email addresses to match MySQL sign-in.
- Missing timestamps, missing references, and conflicts such as two users with the same normalized email stop the import. An invalid row reports its collection and position. Resolve the source data and rerun the check on the empty target. A successful apply makes the target nonempty. Repeat the migration on a fresh database.
- Each imported profile starts without a MySQL password. After verifying the account owner's identity, an operator can set the first password on an active imported profile by its exact legacy UID. The command prompts twice in an interactive terminal and refuses to replace an existing credential.

```powershell
java -cp $appClassPath com.recipeapp.bootstrap.MySqlLegacyCredentialBootstrap '<legacy-user-id>'
```

Compare the import counts with the snapshot, verify roles, and test sign-in, My Recipes, Discover, and Recipe Details against the new database before changing the Tomcat deployment. To roll back the database switch, restore the previous MySQL environment settings and restart Tomcat.


## Review the recipe workflow

1. Sign in and open `/recipe-sharing-platform/recipe-form.jsp`. Create a recipe with a title, category, ingredient, and instruction. An optional image URL can use HTTP or HTTPS.
2. Open My Recipes. The recipe starts in Pending review. The owner can open, edit, or delete it. An approved recipe goes back to Pending review after an owner edit.
3. Sign in as an administrator and open Admin dashboard → Review recipes. Open the recipe to review its contents and select Approve or Reject from the review list.
4. Open Discover and select the approved recipe. Add a cooking note and rate it. Submitting a second rating updates the same record for that account.

The JDBC suite also exercises the service workflow with a fresh test schema, including ownership denial, stale recipe updates, moderation, and comment and rating linkage. It also checks the synthetic import, rollback, and imported-account sign-in.
