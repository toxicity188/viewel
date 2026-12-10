# #0014 Paper build uses Gradle's deprecated configuration creation delegate, which is scheduled for removal in Gradle 10.

- 2026-12-10T20:08:24Z `issue`: Paper build uses Gradle's deprecated configuration creation delegate, which is scheduled for removal in Gradle 10. [paper/build.gradle.kts:6]
- 2026-12-10T20:11:33Z `fix`: Replaced the Paper configuration delegate with configurations.create and migrated MCTest run options to Loom properties. Gradle build and both runClient dry runs passed without those deprecations. [paper/build.gradle.kts]
