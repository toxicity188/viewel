---
name: setup-paper
description: Configure the Paper API as a compile-only Gradle dependency. Use when adding or updating a Paper dependency, changing a Minecraft target version, or reviewing Paper dependency exposure in Viewel.
---

# Set up Paper

1. Identify the target Minecraft version and the Gradle module that uses Paper. Viewel targets Minecraft `26.4` by default.
2. Add the Paper Maven repository to the existing Gradle repository configuration if needed.

   ```kotlin
   maven(url = "https://repo.papermc.io/repository/maven-public/")
   ```

3. Declare `io.papermc.paper:paper-api` only with `compileOnly` in the Paper-dependent module. Use the project's version catalog if one exists and apply the same version selector there.

   | Target Minecraft version | Version selector | Gradle Kotlin DSL example |
   | --- | --- | --- |
   | `26.1` and later | `<version>.build.+` | `compileOnly("io.papermc.paper:paper-api:26.4.build.+")` |
   | `1.21.x` and earlier, through `1.21.11` | `<version>-R0.1-SNAPSHOT` | `compileOnly("io.papermc.paper:paper-api:1.21.4-R0.1-SNAPSHOT")` |

4. Treat Paper as server-provided. Keep Paper and Bukkit types out of the platform-neutral `api` module, including its public signatures.
5. Compile the affected module with the Gradle wrapper. Run `dependencyInsight --dependency io.papermc.paper:paper-api` for that module with `--configuration compileClasspath` and again with `--configuration runtimeClasspath`. Confirm that the compile classpath resolves the target version and that the runtime classpath excludes Paper. For a published module, check that the generated POM and Gradle module metadata also exclude Paper.

[Paper project setup](https://docs.papermc.io/paper/dev/project-setup/)
