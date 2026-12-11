plugins {
    `java-library`
}

group = "io.github.toxicity188.viewel"
version = property("project_version").toString()
java.toolchain.languageVersion.set(JavaLanguageVersion.of(25))

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

tasks.test {
    useJUnitPlatform()
}

tasks.withType<org.gradle.jvm.tasks.Jar>().configureEach {
    from(rootProject.files("LICENSE.md", "THIRD-PARTY.md")) {
        into("META-INF")
    }
}
