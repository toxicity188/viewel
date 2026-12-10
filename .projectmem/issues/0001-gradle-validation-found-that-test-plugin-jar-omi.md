# #0001 Gradle validation found that test-plugin:jar omitted build dependencies for embedded project JARs.

- 2026-12-10T12:12:58Z `issue`: Gradle validation found that test-plugin:jar omitted build dependencies for embedded project JARs. [test-plugin/build.gradle.kts]
- 2026-12-10T12:14:38Z `attempt`: Declared runtimeClasspath build dependencies for the demo JAR; clean build succeeds. (worked)
- 2026-12-10T12:14:47Z `fix`: test-plugin:jar now depends on runtimeClasspath build tasks. Gradle clean test check build javadoc and Paper metadata generation succeeded.
