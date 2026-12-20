# Deploying FinSight

## Free hosting: Render and Neon

Render runs the app (one container, built from the `Dockerfile` in the root folder) and Neon stores the data.

1. At [neon.com](https://neon.com), create a project in the **Singapore** region. Choose **Connect**, turn **Connection pooling** off, choose **Java** and copy the address. It starts with `jdbc:postgresql://` and contains the password, so keep it private.
2. At [render.com](https://render.com), sign in with GitHub and choose **New → Blueprint**, then this repository. `render.yaml` fills in the settings.
3. Paste the Neon address as `DB_URL`, and optionally a `GEMINI_API_KEY`. Click **Apply**.

Every push to `main` then deploys by itself. The free plan has limits:

- The app sleeps after 15 minutes without visitors, and starting again takes about 2 minutes. To keep it awake, have a free monitor such as [UptimeRobot](https://uptimerobot.com) open `https://<your app>.onrender.com/actuator/health/liveness` every 10 minutes. That uses nearly all of Render's 750 free hours a month, so run only this one free app. Render's paid plans don't sleep.
- Recurring transactions are added within an hour after midnight, or when the app next starts if it was asleep.
- Neon keeps only a few hours of history, so make your own backups: `pg_dump -Fc -f finsight.dump "<the postgresql:// address from Neon>"`.

## On your own server

The app runs as three containers: nginx (serves the React app and forwards `/api`), Spring Boot, and PostgreSQL. Only nginx is reachable from outside.

### With a domain

You need a Linux server with Docker (2 GB of memory is enough), ports 80 and 443 open, and a domain whose DNS `A` record points to the server.

```bash
git clone https://github.com/PiyumiRanaweera/finsight.git && cd finsight
cp .env.example .env
openssl rand -hex 32   # run twice: once for DB_PASSWORD, once for JWT_SECRET
nano .env              # fill in both, plus GEMINI_API_KEY and DOMAIN
docker compose -f compose.yml -f compose.https.yml up -d --build --wait
```

Caddy gets and renews the HTTPS certificate by itself. Always use HTTPS on a public server, because sign-ins send passwords.

`DB_PASSWORD` is only applied when the database is first created. Changing it later in `.env` doesn't change it in PostgreSQL.

## Installing it on a phone

Phones only offer to install an app served over HTTPS, so do this after the steps above.

- **Android (Chrome):** open the site, then More → Settings → Install FinSight.
- **iPhone (Safari):** open the site, tap Share, then Add to Home Screen.

## On your own computer

```bash
cp .env.example .env   # fill in DB_PASSWORD and JWT_SECRET
docker compose up -d --build --wait
```

Open http://localhost (set `HTTP_PORT` if port 80 is taken). Variables already set in your shell override `.env`.

## Notifications

They need HTTPS (or localhost) and no setup: the keys are created in the database on first use. Keep the `push_keys` table when moving databases, or everyone has to turn notifications on again. iPhones support them only after the app is added to the home screen. Reminders are sent while the backend is running, bills from 9:00 to 21:00 and the daily reminder from 20:00 to 22:00, in `APP_TIMEZONE`.

## On separate hosting platforms

| Part | Settings |
|---|---|
| Database | Any PostgreSQL 16 |
| Backend (`finsight-backend/Dockerfile`) | `DB_URL` (starting with `jdbc:postgresql://`), `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `GEMINI_API_KEY`, and `CORS_ALLOWED_ORIGINS` set to the frontend's address |
| Frontend (static host) | Build with `VITE_API_URL=https://your-api.example.com/api`, and send unknown paths to `index.html` |

Run one backend instance: rate limits are counted in memory, so each extra instance would allow its own quota.

## Updating

```bash
git pull
docker compose -f compose.yml -f compose.https.yml up -d --build --wait
```

Database changes are applied on startup by Flyway from `finsight-backend/src/main/resources/db/migration`. To change the schema, add the next number, such as `V4__description.sql`. Never edit a migration that has already run.

A database created before Flyway was added is recognised and upgraded automatically. That upgrade signs everyone out once. Back it up first.

## Backup and restore

```bash
docker compose exec -T db pg_dump -U postgres -Fc finsight > finsight.dump
docker compose exec -T db pg_restore -U postgres -d finsight --clean --if-exists < finsight.dump
```

Backups contain everyone's financial data, so store them somewhere private, and not only on the same server.

## Checking on it

```bash
docker compose ps                 # every service should be "healthy" or "running"
docker compose logs -f backend
```

Swagger UI is turned off in production (the `prod` profile) and available in development.
