# ReactionsBot

ReactionsBot adds one emoji to each new Discord server message from a human.
Each server has its own reaction. The default is 🤡. The bot ignores direct
messages and messages from bots.

Download the [standalone JAR](https://github.com/TheOldSailor521/ReactionsBot/releases/download/1.0.1/ReactionsBot-1.0.1-all.jar)
from [release 1.0.1](https://github.com/TheOldSailor521/ReactionsBot/releases/tag/1.0.1)
or [deploy with Docker](#deploy-with-docker). The source code and release
downloads are public.

The current source uses SQLite. Release 1.0.1 still uses JSON. Build from
source to use SQLite until a new release is published.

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

### Pull the public image

The [GHCR package](https://github.com/TheOldSailor521/ReactionsBot/pkgs/container/reactionsbot)
is public. No GitHub account or Docker login is required. Run in Bash:

```bash
IMAGE=ghcr.io/theoldsailor521/reactionsbot:1.0.1
docker pull "$IMAGE"
```

### Start the container

In the same shell, create a private `.env` file in the current directory
containing `BOT_TOKEN=your_discord_bot_token`. Replace the placeholder with
your Discord bot token. Never commit this file.

```bash
docker run -d --name reactionsbot --restart unless-stopped \
  --env-file .env -e SETTINGS_FILE_PATH=/data/settings.json \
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
git clone --depth 1 --branch 1.0.1 https://github.com/TheOldSailor521/ReactionsBot.git
cd ReactionsBot
mkdir -p build/libs
curl -fL https://github.com/TheOldSailor521/ReactionsBot/releases/download/1.0.1/ReactionsBot-1.0.1-all.jar \
  -o build/libs/ReactionsBot-1.0.1-all.jar
IMAGE=reactionsbot:1.0.1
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
| `SETTINGS_DB_PATH` | No | SQLite file, default `settings.db` beside the legacy JSON. Use an absolute path for persistent storage. |
| `SETTINGS_FILE_PATH` | No | Legacy JSON import source, default `settings.json` in the working directory. |

| Task | Linux / macOS | Windows PowerShell |
| --- | --- | --- |
| Start the bot | `./gradlew run` | `.\gradlew.bat run` |
| Build and verify | `./gradlew clean build` | `.\gradlew.bat clean build` |
| Run tests | `./gradlew test` | `.\gradlew.bat test` |
| Check formatting | `./gradlew spotlessCheck` | `.\gradlew.bat spotlessCheck` |
| Apply formatting | `./gradlew spotlessApply` | `.\gradlew.bat spotlessApply` |
| Generate coverage | `./gradlew jacocoTestReport` | `.\gradlew.bat jacocoTestReport` |

After building, run the bundled JAR with `java -jar build/libs/ReactionsBot-1.0.1-all.jar`.
Use the version in `build/libs` if it differs. Logs go to the console and `logs/bot.log`.

## Configure a server

A member with **Manage Server** can run `/configure reaction:👍`. Supply a
single Unicode emoji, such as ❤️ or 👩🏽‍💻. Custom Discord emoji are unsupported.
The new reaction applies to subsequent messages across that server.

## SQLite storage and upgrade from JSON

Stop the old bot and back up the JSON file. Keep the existing
`SETTINGS_FILE_PATH` and working directory or reuse the same Docker volume.
On first start the bot creates the database and imports valid server reactions
in one transaction. For example, `/data/settings.json` maps to
`/data/settings.db` and `custom.json` maps to `custom.db`. For names without
the `.json` suffix, the bot appends `.db`. Set `SETTINGS_DB_PATH` to override
the destination. Use separate files for the database and JSON.

To preconfigure a new database, copy [settings.json.example](settings.json.example)
to the legacy path before first start. Replace the sample key with the server ID.

```json
{
    "123456789012345678": {
        "reaction": "👍"
    }
}
```

Missing JSON produces an empty database. Malformed JSON stops initialization.
Fix it and restart to retry. Invalid entries are logged and skipped. The
original file stays intact, including any extra fields. Once initialized,
the database ignores subsequent JSON changes. Use `/configure` to update
reactions. Stop the bot before backing up or replacing the SQLite database.

## Verification

GitHub Actions runs `./gradlew clean build` on pull requests and pushes to
`main`. Tests run without a Discord token. Open the local reports after a build.

- JUnit results — `build/reports/tests/test/index.html`
- JaCoCo coverage — `build/reports/jacoco/test/html/index.html`
- JaCoCo XML — `build/reports/jacoco/test/jacocoTestReport.xml`

## License

ReactionsBot is licensed under the [MIT License](LICENSE).
Third-party dependencies retain their respective licenses.
