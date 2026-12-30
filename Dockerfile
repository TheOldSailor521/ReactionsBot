FROM amazoncorretto:24 AS builder
WORKDIR /workspace
COPY settings.gradle.kts build.gradle.kts ./
COPY gradle/wrapper/ gradle/wrapper/
COPY src/main/ src/main/
RUN java -classpath gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain --no-daemon shadowJar

FROM eclipse-temurin:25-jre-jammy AS runtime

WORKDIR /app
RUN mkdir /data /app/logs && chown 10001:10001 /data /app/logs
COPY LICENSE /app/LICENSE

ENV SETTINGS_DB_PATH=/data/settings.db
USER 10001:10001
ENTRYPOINT ["java", "-jar", "/app/bot.jar"]

FROM runtime AS from-source
COPY --from=builder /workspace/build/libs/ReactionsBot-*-all.jar /app/bot.jar

# The release workflow packages the exact JAR verified by Gradle.
FROM runtime AS release
COPY build/libs/ReactionsBot-*-all.jar /app/bot.jar
