plugins {
    id("com.diffplug.spotless") version "8.12.0"
    id("com.gradleup.shadow") version "9.6.1"
    application
    jacoco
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
    implementation("com.j256.ormlite:ormlite-jdbc:6.1")
    implementation("org.xerial:sqlite-jdbc:3.55.0.0")

    testImplementation("org.mockito:mockito-core:5.20.0")
    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

jacoco {
    toolVersion = "0.8.14"
}

tasks.jacocoTestReport {
    dependsOn(tasks.test)
    reports {
        xml.required.set(true)
        html.required.set(true)
    }
}

tasks.check {
    dependsOn(tasks.jacocoTestReport)
}

tasks.test {
    jvmArgs("--enable-native-access=ALL-UNNAMED")
    useJUnitPlatform()
    workingDir = layout.buildDirectory.get().asFile
}

spotless {
    java {
        palantirJavaFormat()
        removeUnusedImports()
        importOrder()
        trimTrailingWhitespace()
        endWithNewline()
    }
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(24)
    }
}

application {
    applicationDefaultJvmArgs = listOf("--enable-native-access=ALL-UNNAMED")
    mainClass.set("com.danilkarnovich.discordbot.Main")
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

tasks.shadowJar {
    manifest.attributes["Enable-Native-Access"] = "ALL-UNNAMED"
    filesMatching("META-INF/*.kotlin_module") {
        duplicatesStrategy = DuplicatesStrategy.INCLUDE
    }
}
