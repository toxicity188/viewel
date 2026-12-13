# Install Viewel

Use JDK 25 for Paper. Set `GITHUB_USERNAME` and `GITHUB_TOKEN` in the build environment. For local builds, use a GitHub personal access token (classic) with `read:packages` and access to the Viewel, Itemel, Lexel, and gaml packages. Keep credentials out of source control.

The examples use Viewel 1.0.0. The [version catalog](../gradle/libs.versions.toml) pins Itemel and Lexel to 1.1.0 and gaml to 1.0.0.

## Gradle Kotlin DSL

```kotlin
repositories {
    for (project in listOf("viewel", "itemel", "lexel", "gaml")) {
        val repository = maven("https://maven.pkg.github.com/toxicity188/$project") {
            credentials {
                username = providers.environmentVariable("GITHUB_USERNAME").orNull
                password = providers.environmentVariable("GITHUB_TOKEN").orNull
            }
        }
        exclusiveContent {
            forRepositories(repository)
            filter { includeGroup("io.github.toxicity188.$project") }
        }
    }
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://repo.redlance.org/public") {
        content { includeGroup("org.redlance.mochafloats") }
    }
}

java.toolchain.languageVersion.set(JavaLanguageVersion.of(25))

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.4.build.56-alpha")
    implementation("io.github.toxicity188.viewel:viewel-paper:1.0.0")
    implementation("io.github.toxicity188.itemel:itemel-paper:1.1.0")
}
```

## Maven

In `~/.m2/settings.xml`, add a `<server>` entry for each GitHub repository ID below (`viewel`, `itemel`, `lexel`, `gaml`). Use `${env.GITHUB_USERNAME}` for `<username>` and `${env.GITHUB_TOKEN}` for `<password>`.

```xml
<properties>
    <maven.compiler.release>25</maven.compiler.release>
    <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
</properties>
<repositories>
    <repository>
        <id>viewel</id>
        <url>https://maven.pkg.github.com/toxicity188/viewel</url>
    </repository>
    <repository>
        <id>itemel</id>
        <url>https://maven.pkg.github.com/toxicity188/itemel</url>
    </repository>
    <repository>
        <id>lexel</id>
        <url>https://maven.pkg.github.com/toxicity188/lexel</url>
    </repository>
    <repository>
        <id>gaml</id>
        <url>https://maven.pkg.github.com/toxicity188/gaml</url>
    </repository>
    <repository>
        <id>papermc</id>
        <url>https://repo.papermc.io/repository/maven-public/</url>
    </repository>
    <repository>
        <id>redlance</id>
        <url>https://repo.redlance.org/public</url>
    </repository>
</repositories>
<dependencies>
    <dependency>
        <groupId>io.papermc.paper</groupId>
        <artifactId>paper-api</artifactId>
        <version>26.4.build.56-alpha</version>
        <scope>provided</scope>
    </dependency>
    <dependency>
        <groupId>io.github.toxicity188.viewel</groupId>
        <artifactId>viewel-paper</artifactId>
        <version>1.0.0</version>
    </dependency>
    <dependency>
        <groupId>io.github.toxicity188.itemel</groupId>
        <artifactId>itemel-paper</artifactId>
        <version>1.1.0</version>
    </dependency>
</dependencies>
```

Include the implementation dependencies in your plugin distribution or load them through your plugin's library loader. A dependency declaration alone does not bundle them. Keep the Paper API server-provided. For standalone asset generation, use `io.github.toxicity188.viewel:viewel-resource-pack:1.0.0`.

## Use a local build

Run `./gradlew publishAllPublicationsToVerificationRepository` from the Viewel checkout. This writes all three modules to `build/verification-repo` without uploading them. You still need GitHub Packages access for Itemel, Lexel, and gaml.

In Gradle, remove `"viewel"` from the repository loop above so its exclusive filter no longer applies. Add `maven("/absolute/path/to/viewel/build/verification-repo")` inside `repositories`. See the [independent consumer](../verification/consumer/settings.gradle.kts) for a relative path and group filter. In Maven, replace the `viewel` repository URL with the directory's absolute `file:` URI.

## Publishing

The [release workflow](../.github/workflows/release.yml) publishes `viewel-api`, `viewel-resource-pack`, and `viewel-paper` to GitHub Packages. The [publication configuration](../buildSrc/src/main/kotlin/viewel.publication.gradle.kts) leaves Maven Central publishing and signing disabled. The test plugin stays local.

1. Both workflows use the GitHub actor as `GITHUB_USERNAME` and the workflow's `GITHUB_TOKEN`. Ensure the workflows can read the Itemel, Lexel and gaml packages. Only the release workflow requests package write access.
2. Set `project_version` in `gradle.properties`. Run `./gradlew clean build javadoc`, then `./gradlew publishAllPublicationsToVerificationRepository`. Inspect the artifacts in `build/verification-repo`.
3. Publish a stable GitHub Release with a tag that matches the version exactly, such as `1.0.0`. Prereleases are skipped. Manual runs also require a matching tag.

Run `./gradlew applyLicenses` to add the [source header](../LICENSE_HEADER) to new Java files. The `check` task verifies headers.
