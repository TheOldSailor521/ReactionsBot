# ReactionsBot

ReactionsBot adds one emoji to each new Discord server message from a human.
Each server has its own reaction. The default is 🤡. The bot ignores direct
messages and messages from bots.

Download the [standalone JAR](https://github.com/TheOldSailor521/ReactionsBot/releases/download/1.1.0/ReactionsBot-1.1.0-all.jar)
from [release 1.1.0](https://github.com/TheOldSailor521/ReactionsBot/releases/tag/1.1.0)
or [deploy with Docker](#deploy-with-docker). The source code and release
downloads are public.

**Upgrading from 1.0.1** — Version 1.1.0 stores reactions in SQLite. Existing
JSON settings are not imported. Back up your old settings before upgrading
and run `/configure` for each server that needs a custom reaction. Servers
without a saved reaction use 🤡. Keep the same Docker volume for future updates.

## Set up Discord

1. Create an application in the [Discord Developer Portal](https://discord.com/developers/applications).
2. Open **Bot** and generate a bot token. Keep it private.
3. Configure a **Guild Install** with the `bot` and `applications.commands` scopes.
   Grant **View Channels**, **Read Message History** and **Add Reactions**.
   Check channel overrides if [adding reactions](https://docs.discord.com/developers/resources/message#create-reaction)
   fails in a specific channel.
4. Open the installation link and choose your server.

## Deploy with Docker

Use Docker with Linux x86-64 containers. The image includes Java 25 and runs
as UID 10001. No inbound ports are required.

### Run from source with Docker Compose

From the repository root, copy [.env.example](.env.example) to `.env` and
set `BOT_TOKEN`. Compose builds the JAR inside Docker using JDK 24.
Stop any existing instance using the same volume before starting this one.

```bash
docker compose up -d --build
docker compose logs -f bot
```

Compose passes only `BOT_TOKEN` from the shell or `.env`. The image stores
SQLite at `/data/settings.db` on the existing or newly created
`reactionsbot-data` volume. Local `SETTINGS_DB_PATH` overrides do not apply.
The bot restarts unless manually stopped. Docker rotates console logs at
10 MB and keeps up to three files. Application file logs rotate separately.

Run `docker compose up -d --build` after source updates. Use
`docker compose down` to remove the container and keep the data.
Avoid `docker compose down -v` because it removes the database volume.

### Pull the public image

The [GHCR package](https://github.com/TheOldSailor521/ReactionsBot/pkgs/container/reactionsbot)
is public. No GitHub account or Docker login is required. Run in Bash:

```bash
IMAGE=ghcr.io/theoldsailor521/reactionsbot:1.1.0
docker pull "$IMAGE"
```

### Start the container

In the same shell, create a private `.env` file in the current directory
containing `BOT_TOKEN=your_discord_bot_token`. Replace the placeholder with
your Discord bot token. Never commit this file.

```bash
docker run -d --name reactionsbot --restart unless-stopped \
  --env-file .env \
  -v reactionsbot-data:/data "$IMAGE"
docker logs -f reactionsbot
```

The named volume keeps settings across container replacements. To update the
bot or rotate its token, build or pull the desired version, run `docker stop reactionsbot`
and `docker rm reactionsbot`, then repeat `docker run` with the same volume
and the desired tag. Do not run two instances against the same settings file.

To build the image from source, run `./gradlew clean build` followed by
`docker build -t reactionsbot:local .` from the repository root.

### Optional local build from the release JAR

Run these commands in Bash with Git, curl and Docker installed. This uses
the Dockerfile and JAR from the same release. No GitHub login or local JDK
is required.

```bash
git clone --depth 1 --branch 1.1.0 https://github.com/TheOldSailor521/ReactionsBot.git
cd ReactionsBot
mkdir -p build/libs
curl -fL https://github.com/TheOldSailor521/ReactionsBot/releases/download/1.1.0/ReactionsBot-1.1.0-all.jar \
  -o build/libs/ReactionsBot-1.1.0-all.jar
IMAGE=reactionsbot:1.1.0
docker build -t "$IMAGE" .
```

Then follow [Start the container](#start-the-container) in the same shell.

## Run locally

Install JDK 24 and set `JAVA_HOME` to its installation directory. The repository
includes the Gradle wrapper. Run commands from the repository root.

Copy [.env.example](.env.example) to `.env` and replace the token placeholder.
You can also set the variables in the process environment.

| Variable | Required | Purpose |
| --- | --- | --- |
| `BOT_TOKEN` | Yes | Discord bot token. Startup stops if it is missing or blank. |
| `SETTINGS_DB_PATH` | No | SQLite file, default `settings.db` in the working directory. Use an absolute path for persistent storage. |

| Task | Linux / macOS | Windows PowerShell |
| --- | --- | --- |
| Start the bot | `./gradlew run` | `.\gradlew.bat run` |
| Build and verify | `./gradlew clean build` | `.\gradlew.bat clean build` |
| Run tests | `./gradlew test` | `.\gradlew.bat test` |
| Check formatting | `./gradlew spotlessCheck` | `.\gradlew.bat spotlessCheck` |
| Apply formatting | `./gradlew spotlessApply` | `.\gradlew.bat spotlessApply` |
| Generate coverage | `./gradlew jacocoTestReport` | `.\gradlew.bat jacocoTestReport` |

After building, run the bundled JAR with `java -jar build/libs/ReactionsBot-1.1.0-all.jar`.
Use the version in `build/libs` if it differs. Logs go to the console and `logs/bot.log`.

## Configure a server

A member with **Manage Server** can run `/configure reaction:👍`. Supply a
single Unicode emoji, such as ❤️ or 👩🏽‍💻. Custom Discord emoji are unsupported.
The new reaction applies to subsequent messages across that server.

## SQLite storage

The bot creates the database and parent directories on first start.
The default path is `settings.db` locally and `/data/settings.db` in Docker.
Keep the database on the mounted volume when overriding `SETTINGS_DB_PATH`.
Use `/configure` to update reactions. Stop the bot before backing up or
replacing the database.

## Verification

GitHub Actions runs `./gradlew clean build` and checks Compose on pull requests
and pushes to `main`, `develop`, `release/**` and `hotfix/**`. Tests run without
a Discord token. Open the local reports after a build.

- JUnit results — `build/reports/tests/test/index.html`
- JaCoCo coverage — `build/reports/jacoco/test/html/index.html`
- JaCoCo XML — `build/reports/jacoco/test/jacocoTestReport.xml`

## License

ReactionsBot is licensed under the [MIT License](LICENSE).
Third-party dependencies retain their respective licenses.
