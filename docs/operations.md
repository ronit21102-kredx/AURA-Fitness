# Operations and recovery

## Deploy

Build with `mvn clean package`. Provide a PostgreSQL URL and credentials,
`JWT_SECRET` (Base64, at least 32 decoded bytes), SMTP settings, and a private,
persistent `MEDIA_PRIVATE_DIRECTORY`. Keep the JWT secret and media volume stable
across deployments. The server applies additive Flyway migrations V2–V6 on
startup; keep the database backed up before applying them. Do not modify V1.

Run only one application instance with the current local media storage and
in-memory authentication rate limiter. A shared object store and shared rate
limit backend are required before horizontal scaling. Protect `/prometheus`
with an account JWT or at the network boundary.

## Backup and restore

Back up PostgreSQL with `pg_dump -Fc` and independently back up the directory
configured by `MEDIA_PRIVATE_DIRECTORY`. Both are needed to recover photos.
Restore into a fresh database with `pg_restore`, restore the media directory,
then start the matching application build. Verify `/health`, account login,
Flyway migration count, a journal read, and an authorized photo download.
The CI workflow restores a PostgreSQL dump and verifies the migration history.

To roll back application code, deploy the previous build without dropping the
new additive tables. Roll back the database only by restoring a pre-migration
backup, which also discards newer writes. Preserve a copy of the newer database
before doing that.

## Current limits

The local H2 suite covers an account-owned coaching journal and legacy routes.
CI runs a separate PostgreSQL migration and restore check. Email delivery needs
configured SMTP. Media cleanup runs daily: incomplete uploads expire after one
day, and deleted photos are purged after 30 days. The retention period is a
deployment default and should be reviewed against product policy. Authentication
rate limits reset on process restart and are not shared between instances.
