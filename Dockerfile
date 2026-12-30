FROM eclipse-temurin:25-jre-jammy

WORKDIR /app
RUN mkdir /data /app/logs && chown 10001:10001 /data /app/logs
COPY build/libs/ReactionsBot-*-all.jar /app/bot.jar
COPY LICENSE /app/LICENSE

ENV SETTINGS_DB_PATH=/data/settings.db
USER 10001:10001
ENTRYPOINT ["java", "-jar", "/app/bot.jar"]
