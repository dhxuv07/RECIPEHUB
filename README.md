# Online Recipe Sharing Platform

A Java web application for sharing, discovering, and rating recipes. The application uses Jakarta Servlets, JSP, and MySQL 8 through direct JDBC. Users sign in with a MySQL account and a servlet session.

- Users create recipes, manage their own recipes, and share cooking notes and ratings.
- New recipes start in Pending review. Administrators approve or reject them from the admin panel.
- Signed-in users can find approved recipes in Discover and filter by title and category.
- Administrators manage accounts and review recent activity in the same panel.

## Project structure

| Path | Purpose |
| --- | --- |
| src/main/java/com/recipeapp | Servlets, session filters, services, JDBC repositories, and operator tools |
| src/main/webapp | JSP pages, JavaScript, styles, and images |
| src/main/resources/db/migration | MySQL schema and credential migrations |
| src/test | Unit tests, MySQL integration tests, and synthetic migration fixtures |
| pom.xml | Maven build and WAR packaging |

See [JDBC setup](JDBC_SETUP.md) for database setup, integration tests, and administrator provisioning. It also covers the standalone legacy Firestore import. Routine Tomcat startup and sign-in use MySQL.

## Installation & Setup

### Prerequisites

- JDK 26.
- Apache Maven.
- A current Apache Tomcat 10.1.x binary ZIP unpacked into a dedicated local directory.
- MySQL 8.0.17 or later with V001 and V002 applied to a development schema. Follow [JDBC setup](JDBC_SETUP.md).

### Build and run locally on Windows

From PowerShell, replace the example paths with your local paths. Use a fresh Tomcat directory for the first deployment.

```powershell
Set-Location -LiteralPath 'C:\Study Material\Java_Project'
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-26.0.1'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
$env:CATALINA_HOME = 'C:\Tools\apache-tomcat-10.1.x'
$env:CATALINA_BASE = $env:CATALINA_HOME
$env:RECIPE_DB_URL = 'jdbc:mysql://127.0.0.1:3306/recipe_mysql_dev?sslMode=REQUIRED'
$env:RECIPE_DB_USER = 'recipe_app'
$env:RECIPE_DB_PASSWORD = Read-Host 'MySQL application password' -MaskInput

java -version
mvn -version
& "$env:CATALINA_HOME\bin\version.bat"

mvn -B clean verify
if ($LASTEXITCODE -ne 0) { throw "Maven verification failed." }
Copy-Item -LiteralPath .\target\recipe-sharing-platform.war -Destination "$env:CATALINA_BASE\webapps"
& "$env:CATALINA_HOME\bin\catalina.bat" run
```

The WAR filename gives the app its context path, `/recipe-sharing-platform`. With Tomcat’s default port, open [the local application](http://localhost:8080/recipe-sharing-platform/). For a repeat deployment, stop the foreground server with Ctrl+C, replace the WAR while Tomcat is stopped, and start it from the same configured PowerShell session.

### Verify the deployment

1. Open the home, login, and registration pages.
2. Register or sign in with a development test user and verify that `/user/dashboard.jsp` renders. In that session, request `/admin/api/statistics` with `Accept: application/json` and expect HTTP 403.
3. In a separate browser session, sign in with an existing test admin. Open the Admin link and check that `/admin/dashboard.jsp` returns HTML and `/admin/api/statistics` returns JSON.
4. Open Discover, a recipe detail, Create Recipe, My Recipes, Profile, and the error page. For protected JSPs, verify rendered HTML in a signed-in session.

## Working with the repository

Build output is generated under target. Use a development database for the running app and a separate empty test database for MySQL integration tests. Keep credentials and real migration exports outside the repository.
