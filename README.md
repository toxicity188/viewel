# Viewel

Viewel is a declarative, reactive GUI framework for Minecraft plugins. Define player interfaces in Java or YAML, then use session state, actions, and navigation to drive them.

![The RPG journal open in Minecraft, showing the player portrait, vitals, and navigation buttons](docs/screenshots/profile-en.jpg)

The RPG journal running in Minecraft 26.4. Try it with the [reference plugin](test-plugin/README.md).

- Define localized text with Lexel, items with Itemel, and YAML bundles with gaml. Register your own providers for plugin data.
- Share typed state across views. Keep frame-local values, validate form submissions, and display asynchronous results and sampled animations.
- Choose a native Dialog, a pack-backed Canvas, a read-only chest container, or an Anvil text editor. Register your own presentation through the renderer SPI.
- Generate a standalone resource pack or export assets into your existing pack pipeline.

**Dialog safety.** Native and Canvas require full Dialog sends. The default `owned-only` policy prevents unsolicited Dialog sends. Opting into [`allow-reopen`](docs/sessions.md#automatic-presentation) can reopen a dismissed Dialog or cover another UI. Use [session close callbacks](docs/sessions.md#session-close-callbacks) for work pending at termination.

## Install

Use JDK 25 for the Paper integration. Set `GITHUB_USERNAME` and `GITHUB_TOKEN` in the build environment. The token needs read access to the Viewel, Itemel, Lexel and gaml packages on GitHub.

### Gradle Kotlin DSL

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

### Maven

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

## Open your first view

In your plugin's `onEnable()`, create one engine and store it in a field. Use the same Lexel instance for the engine and PaperItemel.

```java
var lexel = Lexel.<Player>builder().localeProvider(Player::locale).create();
var itemel = PaperItemel.builder(lexel).create();
var profile = new ViewBuilder<Player, ItemStack>(lexel.parse("Profile"))
    .text((player, context) -> Component.text(player.getName()))
    .button(lexel.parse("Close"), ActionIntent.CANCEL, action -> action.session().close())
    .build();
engine = PaperViewel.builder(this, lexel, itemel)
    .view("profile", profile)
    .create();
```

Call `engine.open(player, "profile")` from a command on the Paper main thread or from the player's entity scheduler on Folia. Call `engine.close()` in `onDisable()` on either server. A Folia plugin must also declare `folia-supported: true` in its plugin descriptor.

For a YAML-defined profile, put `profile.yml` in your plugin resources:

```yaml
config-version: 1
views:
  profile:
    title: '<gold>Profile'
    body:
      - {type: text, text: {type: literal, value: 'Equipment'}}
    buttons:
      - {preset: close}
```

Use the builder's declaration binder to load the initial bundle before Paper registers listeners.

```java
var builder = PaperViewel.builder(this, lexel, itemel);
var bundle = builder.gaml().fromYaml(reader, ViewBundle.class);
engine = builder.create(Objects.requireNonNull(bundle));
```

If your application already owns a configured binder, use `PaperViewel.builder(this, gaml, lexel, itemel)`. See [Getting started](docs/getting-started.md) for the plugin lifecycle and [provider and template injection](docs/schema.md#inject-providers-and-templates) for application configuration and reloads.

## Guides

- [User guide](docs/README.md) for views, providers, state, forms, animation, renderers, and resource packs.
- [Compatibility and limits](docs/compatibility.md) for observed server and client coverage, pack targets, and presentation constraints.
- [Reference plugin](test-plugin/README.md) for the RPG journal, equipment enhancement, read-only chest, Anvil editor, and raster map.
- [Development verification](docs/verification.md) for source builds and independent artifact consumers.

## Publishing

The [release workflow](.github/workflows/release.yml) publishes `viewel-api`, `viewel-resource-pack`, and `viewel-paper` to [GitHub Packages](https://github.com/toxicity188/viewel/packages). Maven Central publishing and signing are temporarily disabled. The test plugin stays local.

1. Both workflows use the GitHub actor as `GITHUB_USERNAME` and the workflow's `GITHUB_TOKEN`. Ensure the workflows can read the Itemel, Lexel and gaml packages. Only the release workflow requests package write access.
2. Set `project_version` in `gradle.properties`. Run `./gradlew clean build javadoc`, then `./gradlew publishAllPublicationsToVerificationRepository`. Inspect the artifacts in `build/verification-repo`.
3. Publish a stable GitHub Release with a tag that matches the version exactly, such as `1.0.0`. Prereleases are skipped. Manual runs also require a matching tag.

## License

[MIT](LICENSE.md). Run `./gradlew applyLicenses` to add the [source header](LICENSE_HEADER) to new Java files. The `check` task verifies headers.
