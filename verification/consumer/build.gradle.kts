plugins {
    application
}

java.toolchain.languageVersion.set(JavaLanguageVersion.of(25))

dependencies {
    implementation("io.github.toxicity188.viewel:viewel-paper:1.0.0")
    implementation("io.github.toxicity188.viewel:viewel-resource-pack:1.0.0")
    testImplementation(libs.paper)
    testImplementation(libs.itemel.paper)
    testImplementation(libs.mockito)
    testImplementation(platform(libs.junit))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}

tasks.run {
    dependsOn(tasks.test)
}

application.mainClass.set("Consumer")
