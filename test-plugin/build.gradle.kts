plugins {
    id("viewel.java")
    alias(libs.plugins.shadow)
    alias(libs.plugins.run.paper)
    alias(libs.plugins.resource.factory)
}
dependencies {
    implementation(project(":paper"))
    implementation(libs.anvilgui) {
        isTransitive = false
    }
    implementation(project(":resource-pack"))
    implementation(libs.itemel.paper)
    compileOnly(if (providers.gradleProperty("mctest26_3").isPresent) libs.clientTestPaper else libs.paper)
    testImplementation(platform(libs.junit))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
configurations.runtimeClasspath {
    exclude(group = "net.kyori")
}
tasks.shadowJar {
    archiveClassifier.set("")
    relocate("net.wesjd.anvilgui", "io.github.toxicity188.viewel.demo.internal.anvilgui")
    exclude("META-INF/*.SF", "META-INF/*.RSA", "META-INF/*.DSA", "module-info.class")
}
tasks.jar {
    archiveClassifier.set("plain")
    dependsOn(tasks.shadowJar)
}
tasks.runServer {
    val target = providers.gradleProperty("mctest26_3").isPresent
    minecraftVersion(if (target) "26.3" else "26.4")
    val canvas = providers.gradleProperty("canvas26_4").isPresent
    if (target) {
        runDirectory.set(layout.projectDirectory.dir("run-mctest-26.3"))
    }
    if (canvas) {
        args("--config", "canvas.properties", "--world", "canvas-world")
    }
    args("--host", "127.0.0.1", "--port", if (canvas) "25574" else if (target) "25573" else "25565")
}
paperPluginYaml {
    name = "ViewelTest"
    main = "io.github.toxicity188.viewel.demo.ViewelTest"
    apiVersion = if (providers.gradleProperty("mctest26_3").isPresent) "26.3" else "26.4"
}
