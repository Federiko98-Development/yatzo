# Yatzo

A scorekeeper for Yahtzee nights, for Android and the web. You roll real dice on the table; Yatzo keeps the score.

**[Play on the web](https://yatzo.federicoraponi.it)** · **[Download the Android app](https://github.com/Federiko98-Development/yatzo/releases/latest)** · **[Host it yourself](#host-it-yourself)**

| Home | Your sheet | A lobby | The ranking |
|:-:|:-:|:-:|:-:|
| <img src="docs/home.png" width="180" alt="Home screen"> | <img src="docs/sheet.png" width="180" alt="Sheet of a game played alone, with some boxes filled"> | <img src="docs/lobby.png" width="180" alt="Lobby on another player's turn, with the total covered"> | <img src="docs/ranking.png" width="180" alt="Final ranking with a sharp remark on each player"> |

<p align="center"><img src="docs/board.png" width="640" alt="Scoreboard with QR code, current turn and last move"><br>The scoreboard, for a tablet or a TV</p>

## What it does

- **Quick game:** one sheet, just for you. It works offline.
- **Lobbies:** 2 to 10 players join with a code or a QR code. Several people can share a phone, others can watch.
- **Secret until the end:** you only see your own total. Everybody sees each move as it is made, and the ranking is revealed when the game is over.
- **Safe on the table:** your total stays hidden until you hold down the eye on its card.
- **Only possible scores:** with the official rules, including the upper bonus, extra Yahtzees and the Joker. By default the Yahtzee box can take a zero only when it is the last one left. The last three can be turned off.
- **Contests:** anyone in doubt can pause the game and have a move checked. The host chooses whether it is allowed, and if each player can do it once, three times or without limit.
- **Corrections:** wrong scores can be fixed, even old ones, and the others are told.
- **Scoreboard:** a tablet, computer or TV shows whose turn it is and the last move.
- **Verdicts:** after the ranking, up to three sharp remarks on how the game went: who collapsed, who came back, who missed the bonus by a point.
- **After the game:** a chart of who was ahead, the ranking as a picture to share, the rematch, history and statistics.
- **Groups:** bring together the people you usually play with. The ranking, the head-to-heads and the records fill up by themselves, past games included, and the others see when someone opens a lobby. It needs an account.
- **Medals:** won by playing with friends, from bronze to gold, past games included. They have their own shelf in the profile, and the others see your favourite one on your player card. It needs an account.
- **Help when you need it:** a guide to every box, and an answer to *where do I score these dice?* The host can turn the second one off.
- **Optional account:** confirm your email once, then sign in with a passkey to find your games on every device. There are no passwords.

In Italian and English, light and dark, with six color themes. On Android 12 and later the colors can also follow the wallpaper.

## Install the Android app

1. Download `yatzo.apk` from the [latest release](https://github.com/Federiko98-Development/yatzo/releases/latest).
2. Open it and, if Android asks, allow your browser to install apps.

It needs Android 8 or later. When a newer release is out the home screen tells you: *Update* downloads it from GitHub and Android asks you to confirm. The first time it also asks to let Yatzo install updates. This app talks to `yatzo.federicoraponi.it`. For your own server, [build your own](#your-own-android-app).

On iPhone, use the web version.

## Host it yourself

You need a machine with Docker (x86-64), a domain name, and a reverse proxy with HTTPS such as Nginx Proxy Manager, Caddy or Traefik.

### 1. Start it

```bash
mkdir yatzo && cd yatzo
curl -fO https://raw.githubusercontent.com/Federiko98-Development/yatzo/main/selfhost/compose.yaml
curl -f -o .env https://raw.githubusercontent.com/Federiko98-Development/yatzo/main/selfhost/.env.example
```

Open `.env` and set at least these two:

| Variable | Value |
|---|---|
| `YATZO_PUBLIC_URL` | The address people will open, such as `https://yatzo.example.com` |
| `POSTGRES_PASSWORD` | Any long random text: `openssl rand -hex 24` writes one |

Then:

```bash
docker compose up -d
```

`curl http://localhost:8020/healthz` answers `"status":"ok"` when it is ready.

With Portainer, create a stack, paste [`compose.yaml`](selfhost/compose.yaml) and add the same variables under *Environment variables*, without quotes. Set `BACKUP_DIR` to an absolute path.

Everything else can be changed from `.env` too. [`.env.example`](selfhost/.env.example) explains each variable:

| To change | Variables |
|---|---|
| Port, or the only address that can reach it | `YATZO_PORT` |
| Version, or your own image | `YATZO_VERSION`, `YATZO_IMAGE` |
| [Accounts](#3-turn-on-accounts-optional) | `YATZO_SMTP_*` |
| [Admin page](#4-see-who-plays-optional) | `YATZO_ADMIN_EMAILS` |
| [Backups](#backup-and-restore): folder, time, how many, second copy | `BACKUP_*`, `TZ` |
| [Your own Android app](#your-own-android-app) | `YATZO_ANDROID_*` |

### 2. Put it behind HTTPS

Forward your domain to port `8020` and **allow WebSockets**, which lobbies need. In Nginx Proxy Manager:

1. Add a proxy host with your domain, scheme `http`, the address of the machine and port `8020`.
2. Turn on *Websockets Support*.
3. Under *SSL*, request a certificate and turn on *Force SSL*.

With Caddy, two lines are enough:

```
yatzo.example.com {
	reverse_proxy localhost:8020
}
```

The address must be the same as `YATZO_PUBLIC_URL`: sign-in and passkeys depend on it.

### 3. Turn on accounts (optional)

Accounts need a mail server for the sign-in codes. Without one, everything else still works.

| Variable | Value |
|---|---|
| `YATZO_SMTP_HOST` | Your provider's server, such as `smtp.example.com` |
| `YATZO_SMTP_PORT` | `587` (STARTTLS, the default) or `465` (TLS) |
| `YATZO_SMTP_USER` | Often the full email address |
| `YATZO_SMTP_PASSWORD` | Many providers, Gmail included, want an *app password* instead of your own |
| `YATZO_SMTP_FROM` | The sender, such as `Yatzo <yatzo@example.com>`. Empty: the user above |
| `YATZO_SMTP_SECURITY` | Only for unusual servers: `starttls`, `tls` or `none` |

Run `docker compose up -d` again after every change to `.env`.

### 4. See who plays (optional)

Set `YATZO_ADMIN_EMAILS` to the address of your account, or to more than one separated by commas. Then sign in and open `/admin` on your domain: accounts with the last day they were seen, games played and open lobbies. Scores in progress stay secret there too. An open lobby can be closed for everyone. Admins wear a crown that everyone in the lobby can see.

### Update

```bash
docker compose pull && docker compose up -d
```

Games in progress continue from where they were. To stay on one version, set `YATZO_VERSION` to the ID of its [commit](https://github.com/Federiko98-Development/yatzo/commits/main).

### Backup and restore

The database is saved at start and every night at 03:00, in one file per day of the month (`yatzo-01.dump` … `yatzo-31.dump`).

| Variable | Default | Meaning |
|---|---|---|
| `BACKUP_DIR` | `./backups` | Folder on your machine |
| `BACKUP_SCHEDULE` | `0 3 * * *` | When, in cron format |
| `BACKUP_NAME` | `%d` | A copy replaces the one with the same name: `%d` keeps a month, `%u` a week, `%F` everything |
| `TZ` | `UTC` | Time zone, such as `Europe/Rome` |
| `BACKUP_S3_*` | | Second copy on Cloudflare R2, Backblaze B2, MinIO, AWS or similar |

Set the second copy if you can: a backup on the same disk is lost with the disk.

```bash
# Save now
docker compose exec backup backup

# Restore the 25th into a new database, next to the one in use
docker compose exec backup createdb yatzo_restored
docker compose exec backup pg_restore --exit-on-error -d yatzo_restored /backups/yatzo-25.dump
```

When the restored data looks right, swap the two databases:

```bash
docker compose stop app
docker compose exec db psql -U yatzo -d postgres \
  -c 'ALTER DATABASE yatzo RENAME TO yatzo_old' \
  -c 'ALTER DATABASE yatzo_restored RENAME TO yatzo'
docker compose start app
```

### Your own Android app

The address of the server is part of the app, so build one for your domain. You need JDK 21 and the Android SDK.

```bash
cd app
./gradlew :androidApp:assembleDebug -Pyatzo.baseUrl=https://yatzo.example.com
```

The app is `app/androidApp/build/outputs/apk/debug/androidApp-debug.apk`. To install it next to the official one, add `-Pyatzo.applicationId=com.example.yatzo` and set the same name in `YATZO_ANDROID_PACKAGE`.

For passkeys and for invite links that open the app, put the SHA-256 of its certificate in `YATZO_ANDROID_CERT_SHA256`:

```bash
keytool -list -v -keystore ~/.android/debug.keystore -storepass android | grep SHA256:
```

A debug build is fine for you and your friends. To sign releases with your own key, see [Releases](#releases).

## Development

You need JDK 21, Go 1.27, the Android SDK and, for the database tests, Docker.

| Folder | Content |
|---|---|
| `app/` | Kotlin Multiplatform and Compose: `designsystem`, `shared`, `androidApp`, `webApp` |
| `server/` | Go with Gin and PostgreSQL: serves the website, the API and the WebSocket |
| `rules-tests/` | Test cases of the rules, run by both Kotlin and Go |
| `selfhost/` | Stack for your own server |
| `deploy/` | Stack of yatzo.federicoraponi.it |

```bash
# Website
(cd app && ./gradlew :webApp:composeCompatibilityBrowserDistribution)

# Server on http://localhost:8080, without a database. Sign-in codes are written in the log.
(cd server && YATZO_WEB_DIR=../app/webApp/build/dist/composeWebCompatibility/productionExecutable go run ./cmd/yatzo)

# Android app for the local server, from the emulator
(cd app && ./gradlew :androidApp:installDebug -Pyatzo.baseUrl=http://10.0.2.2:8080)

# Tests. The database ones run only with YATZO_TEST_DATABASE_URL.
(cd server && go test ./...)
(cd app && ./gradlew :shared:testAndroidHostTest)

# Linter of the server, as in the CI
(cd server && docker run --rm -v "$PWD:/src" -w /src golangci/golangci-lint:v2.16.0 golangci-lint run)
```

The queries are in `server/internal/store/queries` and [sqlc](https://sqlc.dev) turns them into Go code. After changing one, or a migration, run the command at the top of `server/sqlc.yaml`.

The design is described in [PLAN.md](PLAN.md) (in Italian).

### Releases

- **Website and server:** every push to `main` that passes the tests is published as `ghcr.io/federiko98-development/yatzo:latest` and goes online.
- **Android:** set the version in `app/gradle.properties` and push it to `main`; then a tag with the same version, such as `v1.0.0`, builds the signed app and publishes it as a GitHub release. Before the first one, run `scripts/create-keystore.sh` once: it creates the signing key and stores it in the secrets of the repository. Keep a copy of the key, because without it installed apps can never be updated.

A fork publishes its own image and app. Set these in the GitHub settings of the repository, under *Secrets and variables → Actions*:

| Name | Kind | Meaning |
|---|---|---|
| `YATZO_PUBLIC_URL` | Variable | Address of your server, used by the app and to check that a new version is online |
| `YATZO_ANDROID_PACKAGE` | Variable | Package name of your app |
| `PORTAINER_WEBHOOK_URL` | Secret, optional | Called after every push. It updates a Portainer stack that follows the `deploy` branch |
| `YATZO_KEYSTORE_*` | Secrets | Written by `scripts/create-keystore.sh` |

## License

[MIT](LICENSE). The font is Google Sans Flex, reduced to Latin characters, under the [OFL](app/designsystem/licenses/GoogleSansFlex-OFL.txt).

Yatzo is a personal project, not affiliated with Hasbro, the owner of the Yahtzee trademark.
