plugins {
    id("viewel.publication")
}

dependencies {
    api(libs.itemel.asProvider())
    api(libs.lexel.asProvider())
    api(libs.gaml)
    implementation(libs.lexel.gaml)
    testImplementation(platform(libs.junit))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(21)
}
