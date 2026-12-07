plugins {
    java
}

group = "com.akashic"
version = providers.gradleProperty("pluginVersion").getOrElse("0.3.1")

repositories {
    mavenCentral()
    // Multiverse-Core 2.5 (the server's version): only its API is compiled against, it is not bundled.
    maven("https://repo.onarandombox.com/content/groups/public/") {
        mavenContent { includeGroup("com.onarandombox.multiversecore") }
    }
    // PlaceholderAPI 2.11.6 (the server's version): optional, only its API is compiled against.
    maven("https://repo.extendedclip.com/releases/") {
        mavenContent { includeGroup("me.clip") }
    }
}

dependencies {
    /*
     * The Bukkit API exactly as the production Crucible ships it (1.7.10-staging-67b53034): with Crucible's
     * backports (sendTitle, BossBar, Particle, ChatMessageType.ACTION_BAR). No public repository hosts it; the jar
     * holds only org.bukkit (no craftbukkit) and net.md_5.bungee, extracted by scripts/extract-crucible-api.sh.
     */
    compileOnly(files("libs/crucible-api-1.7.10-staging-67b53034.jar"))

    /*
     * kunftig-api at the commit the production mod was built from (8349814, API 13), built by
     * scripts/build-kunftig-api.sh. At runtime the classes come from the Kunftig mod; without it the plugin
     * falls back to Crucible's own particles.
     */
    compileOnly(files("libs/kunftig-api-0.1.0-dev-8349814.jar"))

    compileOnly("com.onarandombox.multiversecore:Multiverse-Core:2.5") { isTransitive = false }
    compileOnly("me.clip:placeholderapi:2.11.6") { isTransitive = false }
    compileOnly("org.jetbrains:annotations:24.1.0") // only so -Werror does not trip on its annotations

    testImplementation(files("libs/crucible-api-1.7.10-staging-67b53034.jar"))
    testImplementation("com.google.guava:guava:20.0")
    testImplementation("org.yaml:snakeyaml:1.9")
    testImplementation("commons-lang:commons-lang:2.6")
    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(21))
}

tasks.withType<JavaCompile>().configureEach {
    // The production server runs Java 21 (Expeditions already ships Java 21 bytecode there).
    options.release.set(21)
    options.encoding = "UTF-8"
    options.compilerArgs.addAll(listOf("-Xlint:all", "-Xlint:-processing", "-Werror"))
}

tasks.processResources {
    val props = mapOf("version" to project.version)
    inputs.properties(props)
    filteringCharset = "UTF-8"
    filesMatching("plugin.yml") { expand(props) }
}

tasks.jar {
    archiveBaseName.set("HoshiekyBlock")
    manifest {
        attributes(
            "Implementation-Title" to "HoshiekyBlock",
            "Implementation-Version" to project.version,
        )
    }
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}
