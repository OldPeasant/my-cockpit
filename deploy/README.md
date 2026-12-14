# Deploying My Cockpit

The stack (SPEC.md §11) is three containers from `docker-compose.yml`:

| Service | Image | Role |
|---|---|---|
| `caddy` | `caddy:2` | TLS (Let's Encrypt for `COCKPIT_DOMAIN`), security headers, reverse proxy. The only service with published ports |
| `server` | built from the repo's `Dockerfile` | Spring Boot API + the Angular SPA under `/`, runs as uid 10001 |
| `postgres` | `postgres:16-alpine` | Database |

Volumes: `postgres-data` (database), `cockpit-data` (the server's data dir `/data`: files, blobs),
`caddy-data` (certificates, keep it to avoid hitting Let's Encrypt rate limits), `caddy-config`.
Compose prefixes them with the project name (`cockpit_postgres-data`, ...).

## First deploy

Needs a Linux host with Docker (Compose v2) or Podman (+ `podman-compose`), a DNS name pointing to it,
and ports 80 and 443 open (80 is needed for the ACME HTTP challenge).

1. Get the code: `git clone <repo> /opt/my-cockpit && cd /opt/my-cockpit`.
2. Generate the configuration: `sh deploy/gen-env.sh cockpit.example.org`. It writes `deploy/.env`
   (mode 600) with a random `COCKPIT_MASTER_KEY` and database password. Review the other values in it.
3. **Back up `deploy/.env` outside the server** (password manager). Without `COCKPIT_MASTER_KEY` the stored
   mail passwords and OAuth tokens can't be decrypted, also not from a backup.
4. Create the shared network once (Caddy also serves other stacks on this host through it, e.g. recipies):
   `docker network create web`. Then build and start: `docker compose -f deploy/docker-compose.yml up -d --build`. The first build takes a
   few minutes (npm and Gradle downloads).
5. Check: `curl https://cockpit.example.org/actuator/health` → `{"status":"UP"}`.
   Logs: `docker compose -f deploy/docker-compose.yml logs -f server` (JSON lines).
6. Open `https://cockpit.example.org` and run the setup (owner account, TOTP).
7. Set up the host backup (below).

### Local test (no public domain)

```sh
sh deploy/gen-env.sh localhost
docker network inspect web >/dev/null 2>&1 || docker network create web   # Caddy's shared network
# rootless Podman can't bind ports < 1024: set COCKPIT_HTTP_PORT=18080 and COCKPIT_HTTPS_PORT=18443 in deploy/.env
docker compose -f deploy/docker-compose.yml up -d --build
curl -k https://localhost:18443/actuator/health     # -k: certificate from Caddy's internal CA
docker compose -f deploy/docker-compose.yml down     # add -v to delete the volumes too
```

## Update

```sh
git pull
docker compose -f deploy/docker-compose.yml up -d --build
```

Flyway migrates the database on startup. Take a backup first (in-app backup or `host-backup.sh`).

## Configuration

All settings are in `deploy/.env` (template: `.env.example`): `COCKPIT_DOMAIN`, `COCKPIT_MASTER_KEY`,
`POSTGRES_PASSWORD`, the published ports, and the optional OAuth apps (`GOOGLE_CLIENT_ID/SECRET`,
`MS_CLIENT_ID/SECRET/TENANT`). The server gets `SPRING_DATASOURCE_*` and `COCKPIT_DATA_DIR=/data` from the
compose file. `COCKPIT_PUSH_SUBJECT` (optional) is the Web Push contact sent to the browsers' push services
(`mailto:` or `https:`, default `https://<COCKPIT_DOMAIN>`).

Passkeys (optional, all empty by default):

| Variable | Default when empty | Purpose |
|---|---|---|
| `COCKPIT_AUTH_PASSKEY_RP_ID` | `COCKPIT_DOMAIN` | Domain the passkeys are bound to |
| `COCKPIT_AUTH_PASSKEY_ORIGINS` | `https://<COCKPIT_DOMAIN>` | Comma-separated accepted origins. Replaces the default, so list the web origin too |
| `COCKPIT_AUTH_PASSKEY_RP_NAME` | `My Cockpit` | Name the authenticator shows |
| `COCKPIT_AUTH_PASSKEY_ANDROID_FINGERPRINTS` | none | Comma-separated SHA-256 fingerprints of the Android app's signing certificate(s) |
| `COCKPIT_AUTH_PASSKEY_ANDROID_PACKAGE` | `ch.sonensei.cockpit` | Package name of the Android app |

The web app works without them. Passkeys in the Android app need two things, both from
`COCKPIT_AUTH_PASSKEY_ANDROID_FINGERPRINTS`:

1. **Digital Asset Links.** Credential Manager only offers passkeys for an RP ID whose domain lists the app in
   `https://<RP ID>/.well-known/assetlinks.json` (relation `delegate_permission/common.get_login_creds`, the
   package and the fingerprints). The server serves that file without login; without fingerprints it is `[]`.
   If `COCKPIT_AUTH_PASSKEY_RP_ID` is not `COCKPIT_DOMAIN` (e.g. the parent domain), serve the same file on the
   RP ID's host yourself.
2. **The app's origin.** The app signs in with the origin `android:apk-key-hash:<base64url, no padding, of the
   certificate's SHA-256>`. The server accepts that origin for every configured fingerprint, in addition to the
   web origin (or `COCKPIT_AUTH_PASSKEY_ORIGINS`), so it never has to be listed by hand.

The fingerprint is printed as hex with colons (`AB:CD:...`, 32 bytes; lower case or without colons works too). The
APK is signed with scheme v2/v3 only, so use `apksigner` (Android SDK `build-tools/<version>/`), not
`keytool -printcert -jarfile`, or read the keystore:

```sh
apksigner verify --print-certs cockpit.apk | grep 'SHA-256 digest'
keytool -list -v -keystore release.jks -alias <alias> | grep 'SHA256:'
# deploy/.env:
COCKPIT_AUTH_PASSKEY_ANDROID_FINGERPRINTS=AB:CD:...:EF
curl https://cockpit.example.org/.well-known/assetlinks.json     # check
```

List one fingerprint per key that signs installed apps (e.g. the release key and, while testing, the debug key).
To see the app origin of a fingerprint (it is what the server accepts):

```sh
echo 'AB:CD:...:EF' | python3 -c 'import base64,sys; print("android:apk-key-hash:" + base64.urlsafe_b64encode(bytes.fromhex(sys.stdin.read().strip().replace(":", ""))).decode().rstrip("="))'
```

Restart the server after changing it: `docker compose -f deploy/docker-compose.yml up -d server`.

Security headers (HSTS, CSP, `X-Content-Type-Options`, `frame-ancestors`, ...) are set in `Caddyfile`.
They replace the server's headers, except `Content-Security-Policy`: Caddy's app-wide CSP is only a default,
used when the server sent none, so the server can send a stricter CSP for a single response.
Caddy hides `/actuator/*` except `/actuator/health`.

## Android app

CI builds the release APK (job `android-apk`, artifact `cockpit-android`). It is signed with the keystore in the
repository secrets `ANDROID_KEYSTORE_BASE64` (`base64 -w0 release.jks`), `ANDROID_KEYSTORE_PASSWORD`,
`ANDROID_KEY_ALIAS` and `ANDROID_KEY_PASSWORD`; without them it is debug-signed (fine for testing, but keep one
key: Android only installs an update signed with the same key). Copy both files of the artifact into the data dir,
then logged-in users can download the app at `https://<COCKPIT_DOMAIN>/download/android`:

```sh
docker compose -f deploy/docker-compose.yml exec server mkdir -p /data/android
docker compose -f deploy/docker-compose.yml cp cockpit.apk server:/data/android/cockpit.apk
docker compose -f deploy/docker-compose.yml cp output-metadata.json server:/data/android/output-metadata.json
```

## Host backup

The in-app backup (Settings → Backup) runs on demand only. Also back up the host regularly:
`deploy/host-backup.sh` is an example that dumps the database (`pg_dump -Fc`) and the data dir (tar) and
stores both with [restic](https://restic.net):

```sh
export RESTIC_REPOSITORY=sftp:backup@nas:/cockpit RESTIC_PASSWORD_FILE=/root/.restic-pw
sh deploy/host-backup.sh        # e.g. daily from cron; keeps 7 daily, 4 weekly, 12 monthly snapshots
```

Restore into a fresh stack (same `deploy/.env`):

```sh
restic restore latest --tag cockpit --target /tmp/restore
docker compose -f deploy/docker-compose.yml up -d postgres
docker compose -f deploy/docker-compose.yml exec -T postgres \
  pg_restore -U cockpit -d cockpit --clean --if-exists < /tmp/restore/var/tmp/cockpit-backup/cockpit.pgdump
docker compose -f deploy/docker-compose.yml run --rm -T --no-deps --entrypoint tar server \
  -C /data -xf - < /tmp/restore/var/tmp/cockpit-backup/data.tar
docker compose -f deploy/docker-compose.yml up -d
```
