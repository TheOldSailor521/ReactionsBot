plugins {
    id("com.gradleup.shadow") version "9.6.1"
    application
}

group = "com.danilkarnovich.discordbot"
version = "1.0.1"

repositories {
    mavenCentral()
}

dependencies {
    implementation("net.dv8tion:JDA:6.8.0")
    implementation("net.fellbaum:jemoji:2.1.0")
    implementation("ch.qos.logback:logback-classic:1.6.10")
    implementation("io.github.cdimascio:dotenv-java:3.3.0")
    implementation("org.json:json:20261213")
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(24)
    }
}

application {
    mainClass.set("com.danilkarnovich.discordbot.Main")
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

tasks.shadowJar {
    filesMatching("META-INF/*.kotlin_module") {
        duplicatesStrategy = DuplicatesStrategy.INCLUDE
    }
}
