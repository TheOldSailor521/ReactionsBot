# ReactionsBot

ReactionsBot adds one emoji to each new Discord server message from a human.
Each server has its own reaction. The default is 🤡. The bot ignores direct
messages and messages from bots.

Download the [standalone JAR](https://github.com/TheOldSailor521/ReactionsBot/releases/download/1.0.1/ReactionsBot-1.0.1-all.jar)
from [release 1.0.1](https://github.com/TheOldSailor521/ReactionsBot/releases/tag/1.0.1)
or [deploy with Docker](#deploy-with-docker). The source code and release
downloads are public.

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

### Build from the public release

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

### Alternatively, pull from GHCR

The registry requires separate access. If you have package access, run
`docker login ghcr.io -u YOUR_GITHUB_USERNAME` and enter a
[personal access token (classic) with `read:packages`](https://docs.github.com/en/packages/working-with-a-github-packages-registry/working-with-the-container-registry)
at the password prompt.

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

## Run locally

Install JDK 24 and set `JAVA_HOME` to its installation directory. The repository
includes the Gradle wrapper. Run commands from the repository root.

Copy [.env.example](.env.example) to `.env` and replace the token placeholder.
You can also set the variables in the process environment.

| Variable | Required | Purpose |
| --- | --- | --- |
| `BOT_TOKEN` | Yes | Discord bot token. Startup stops if it is missing or blank. |
| `SETTINGS_FILE_PATH` | No | Defaults to `settings.json` in the working directory. Use an absolute path for persistent storage. |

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

The bot creates the settings file and parent directories on first start.
To preconfigure servers, copy [settings.json.example](settings.json.example)
to the configured path before starting. Replace the sample key with the server ID.

```json
{
    "123456789012345678": {
        "reaction": "👍"
    }
}
```

Stop the bot before editing the file manually. It loads settings at startup.
An invalid entry is logged and preserved on disk while the server uses the
default reaction. If the file cannot be parsed as a JSON object, startup stops
and the file stays intact.

## Verification

GitHub Actions runs `./gradlew clean build` on pull requests and pushes to
`main`. Tests run without a Discord token. Open the local reports after a build.

- JUnit results — `build/reports/tests/test/index.html`
- JaCoCo coverage — `build/reports/jacoco/test/html/index.html`
- JaCoCo XML — `build/reports/jacoco/test/jacocoTestReport.xml`

## License

ReactionsBot is licensed under the [MIT License](LICENSE).
Third-party dependencies retain their respective licenses.
