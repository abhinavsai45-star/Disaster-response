# Disaster Alert & Emergency Response System

A Java 17 emergency coordination simulation with a Swing desktop application and an additional local browser interface. Both interfaces use the same JDBC services, validation, permissions and database. MySQL is the persistent database option. The default H2 in-memory database makes the demo runnable without a database server.

## Project structure

```text
disaster-response/
  pom.xml
  README.md
  .vscode/launch.json
  database/mysql.sql
  src/main/resources/
    schema.sql
    style.css
  src/main/java/org/disaster/
    Main.java          startup and alert polling
    Database.java      JDBC connections and queries
    Domain.java        accounts, disaster types and severity
    Passwords.java     password hashing
    Bootstrap.java     administrator creation
    Seed.java          fictional demo data
    DirectoryDefaults.java  Telangana emergency directory defaults
    Service.java       application operations and access checks
    Catalog.java       pages and form definitions
    Views.java         shared display and CSV helpers
    Desktop.java       Swing interface
    Web.java           local HTTP interface
  src/test/java/org/disaster/
    ServiceTest.java   automated service tests
```

## Requirements

Install JDK 17 or newer and Maven 3.9 or newer. Install MySQL 8.0 or newer for persistent use. Ensure `java -version` and `mvn -version` work in your terminal. Maven downloads the JDBC drivers and test dependencies on the first build.

## Run the demo

1. Open a terminal in this project folder.
2. Run `mvn test` to compile and run the service tests.
3. Run `mvn compile exec:java` for Swing.
4. Or run `mvn compile exec:java "-Dexec.args=--web"` for the browser interface. Open http://127.0.0.1:8080/ on the same computer. Stop the server with Ctrl+C. Set `DISASTER_PORT` to choose another port.
5. The default H2 database exists only while the application is running. Demo changes reset on restart. Use MySQL to retain changes.

### Demo accounts

| Role | Email | Password |
| --- | --- | --- |
| Resident | resident@demo.local | ResidentDemo2026! |
| Administrator | admin@demo.local | AdminDemo2026! |

Demo locations, contacts, teams and incidents are fictional. Replace directory entries with verified local information before any real use. The demo never contacts emergency services.

## MySQL setup on Windows

1. Install and start MySQL Server. Create the database and tables by running the script in MySQL Workbench, or from PowerShell in the project folder run `Get-Content -Raw database/mysql.sql | mysql -u root -p`. The script uses `CREATE TABLE IF NOT EXISTS` and preserves existing tables.
2. Set the connection values in the terminal used to launch the application. Replace the example account and password with your database credentials.

```powershell
$env:DISASTER_DB_URL = "jdbc:mysql://localhost:3306/disaster_response"
$env:DISASTER_DB_USER = "your_database_user"
$env:DISASTER_DB_PASSWORD = "your_database_password"
```

3. Alternatively, after creating the database itself, initialize its tables from the application with `mvn compile exec:java "-Dexec.args=--init --init-only"`.
4. Create an administrator. Set these variables for the creation command, then remove the password variable from your shell.

```powershell
$env:DISASTER_ADMIN_NAME = "Local Administrator"
$env:DISASTER_ADMIN_EMAIL = "admin@example.org"
$env:DISASTER_ADMIN_PASSWORD = "replace-with-a-long-password"
mvn compile exec:java "-Dexec.args=--create-admin --init-only"
Remove-Item Env:DISASTER_ADMIN_PASSWORD
```

5. Run `mvn compile exec:java` or `mvn compile exec:java "-Dexec.args=--web"`. MySQL mode does not create demo accounts or data automatically. For a disposable test database only, `--seed` explicitly adds the demo accounts and fictional records.

Environment variables apply to the current terminal. On macOS or Linux use shell exports with the same names. Do not commit database passwords.

## VS Code

1. Install the Extension Pack for Java and open the `disaster-response` folder containing `pom.xml`.
2. Select your JDK 17+ with **Java: Configure Java Runtime** if prompted. Wait for Maven project import.
3. Open the integrated terminal and run the commands above. Set MySQL environment variables in that terminal if using MySQL.
4. For debugging, use **Run and Debug** and select **Swing desktop** or **Local web**. The included launch configurations use the default demo database unless environment variables are supplied to VS Code.

IntelliJ IDEA and Eclipse can also import the Maven project and run `org.disaster.Main`. Pass `--web` as a program argument for the browser interface.

## Using the application

1. Register a resident or sign in with the demo resident account.
2. Submit a disaster report with type, location, description and severity. It begins as PENDING. Request assistance separately from the Assistance requests page.
3. Sign in as an administrator. Open Disaster reports and verify or reject the report by ID.
4. Open Emergency alerts and broadcast a verified report. Leave instructions blank to use the disaster type guidance. Edit instructions or close the alert from the same page.
5. Open Rescue assignments and assign an available team to a verified report. Update the assignment from DISPATCHED to ON_SITE and then COMPLETED, or use Simulate next step to advance one stage at a time. The team becomes available again and the report resolves when all its assignments complete.
6. Manage shelters, team details, directory entries and user access from the administrator dashboard. Update assistance request status on its page.
7. Residents can search shelters by area or address, view active alerts, track their own reports and assignments, and update their profile. Administrators can view all incident history and analytics. Reports, history and analytics support CSV export where authorized.

The interface refreshes overview, alerts and assignment views every 30 seconds. The application polls active alerts into a notification queue every 10 seconds. Status changes are simulated by administrator updates and persisted in the database. Shelter search uses text matching and available capacity is calculated from recorded occupancy.

## Data model

Users own disaster reports and assistance requests. Reports have incident history, emergency alerts and rescue assignments. Assignments reference rescue teams. Shelters and emergency directory entries are independently managed. Admin accounts are stored separately. The schema contains primary keys, foreign keys and a shelter capacity constraint.

## Scope and limitations

This is a local coordination simulation. Alerts appear in the application; there is no SMS, telephone, external dispatch, geolocation, or connection to government warning feeds. The web server binds to the loopback interface and is intended for local demonstration. Real emergency deployment requires operational review, verified local guidance, appropriate hosting and independently validated integrations. The bundled demo credentials must never be used for real operations.

For immediate danger, contact the appropriate local emergency services.


### Telangana emergency directory

Default entries use Police 100, Fire 101, Ambulance 108 and State Control Room 1070. For immediate emergencies dial 112. Sources are the [Telangana Police helpline directory](https://dial112.telangana.gov.in/about) and [Hyderabad district helplines](https://hyderabad.telangana.gov.in/helpline/). Existing demo placeholders are updated on startup. Administrators can edit service details and contacts.
