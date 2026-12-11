plugins {
    application
}

java.toolchain.languageVersion.set(JavaLanguageVersion.of(25))

dependencies {
    implementation("io.github.toxicity188.viewel:viewel-paper:1.0.0")
    implementation("io.github.toxicity188.viewel:viewel-resource-pack:1.0.0")
}

application.mainClass.set("Consumer")
