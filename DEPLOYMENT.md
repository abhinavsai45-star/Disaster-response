# Hosting the web application

The Dockerfile builds the Java web application and starts it in hosted mode. Hosted mode requires MySQL and does not seed demo accounts.

## Before deploying

1. Create a MySQL database named `disaster_response` on your hosting provider.
2. Configure these environment variables for the web service:
   - `DISASTER_DB_URL` — a JDBC URL such as `jdbc:mysql://database-host:3306/disaster_response`
   - `DISASTER_DB_USER` and `DISASTER_DB_PASSWORD` — your database account values
   - `PORT` — the port provided by the hosting platform
3. The container initializes the tables on startup. The database account needs permission to create and update those tables.
4. Create an administrator as a one-time command in an environment with the same database variables. Set `DISASTER_ADMIN_NAME`, `DISASTER_ADMIN_EMAIL` and `DISASTER_ADMIN_PASSWORD`, then run `java -cp 'classes:lib/*' org.disaster.Main --hosted --create-admin --init-only` inside the container. Remove the admin password variable afterward.

## Deploy with a Docker web service

Push this project folder to a repository you control, then connect that repository to a Docker web service on your chosen provider. Select the folder containing this Dockerfile as the build root. Set the database variables in the provider's environment settings and deploy. The provider supplies the public URL.

See [Render Docker documentation](https://render.com/docs/docker) or [Railway MySQL documentation](https://docs.railway.com/databases/mysql) for provider-specific steps. Hosting and database charges depend on the provider and plan.

## Scope

The application remains a disaster response simulation. It does not contact emergency services. Review the application and its handling of personal information before any real-world use.
