plugins {
    id("viewel.publication")
    alias(libs.plugins.shadow)
}

val embedded = configurations.create("embedded")

dependencies {
    embedded(libs.folialib) {
        isTransitive = false
    }
    compileOnly(libs.folialib) {
        isTransitive = false
    }
    embedded(libs.anvilgui) {
        isTransitive = false
    }
    compileOnly(libs.anvilgui) {
        isTransitive = false
    }
    testImplementation(platform(libs.junit))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation(libs.mockito)
    testImplementation(if (providers.gradleProperty("mctest26_3").isPresent) libs.clientTestPaper else libs.paper)
    testRuntimeOnly(libs.folialib) { isTransitive = false }
    testRuntimeOnly(libs.anvilgui) { isTransitive = false }
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    implementation(libs.lexel.gaml)
    api(project(":api"))
    api(project(":resource-pack"))
    compileOnly(if (providers.gradleProperty("mctest26_3").isPresent) libs.clientTestPaper else libs.paper)
}

shadow {
    addShadowVariantIntoJavaComponent = false
}

// Keep the Java component and its metadata while embedding only the relocated adapters.
tasks.shadowJar {
    configurations = listOf(embedded)
    archiveClassifier.set("adapter")
    relocate("com.tcoded.folialib", "io.github.toxicity188.viewel.paper.internal.folialib")
    relocate("net.wesjd.anvilgui", "io.github.toxicity188.viewel.paper.internal.anvilgui")
}

tasks.jar {
    val compiledClasses = sourceSets.main.get().output.classesDirs.files
    eachFile {
        if ((name.startsWith("PaperAnvil") || name.startsWith("PlayerScheduler"))
            && compiledClasses.any { file.startsWith(it) }
        ) {
            exclude()
        }
    }
    from(tasks.shadowJar.map { zipTree(it.archiveFile.get().asFile) }) {
        include(
            "io/github/toxicity188/viewel/paper/PlayerScheduler*.class",
            "io/github/toxicity188/viewel/paper/internal/folialib/**",
            "io/github/toxicity188/viewel/paper/PaperAnvil*.class",
            "io/github/toxicity188/viewel/paper/internal/anvilgui/**"
        )
    }
}
