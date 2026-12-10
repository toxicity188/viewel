plugins {
    id("viewel.publication")
    alias(libs.plugins.shadow)
}
val embedded by configurations.creating

dependencies {
    embedded(libs.anvilgui) { isTransitive = false }
    compileOnly(libs.anvilgui) { isTransitive = false }
    api(project(":api"))
    compileOnly(if (providers.gradleProperty("mctest26_3").isPresent) libs.clientTestPaper else libs.paper)
}

// Keep the Java component and its metadata while embedding only the relocated adapter.
tasks.shadowJar {
    configurations = listOf(embedded)
    archiveClassifier.set("adapter")
    relocate("net.wesjd.anvilgui", "io.github.toxicity188.viewel.paper.internal.anvilgui")
}
tasks.jar {
    val compiledClasses = sourceSets.main.get().output.classesDirs.files
    eachFile {
        if (name.startsWith("PaperAnvil") && compiledClasses.any { file.startsWith(it) }) exclude()
    }
    from(tasks.shadowJar.map { zipTree(it.archiveFile.get().asFile) }) {
        include("io/github/toxicity188/viewel/paper/PaperAnvil*.class", "io/github/toxicity188/viewel/paper/internal/anvilgui/**")
    }
}