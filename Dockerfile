FROM eclipse-temurin:25-jre-jammy

WORKDIR /app
RUN mkdir /data /app/logs && chown 10001:10001 /data /app/logs
COPY build/libs/ReactionsBot-*-all.jar /app/bot.jar
COPY LICENSE /app/LICENSE

# SQLite defaults to /data/settings.db beside the legacy import file.
ENV SETTINGS_FILE_PATH=/data/settings.json
USER 10001:10001
ENTRYPOINT ["java", "-jar", "/app/bot.jar"]
