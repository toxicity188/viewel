plugins { id("net.fabricmc.fabric-loom") version "1.19.7" }
repositories {
    mavenCentral()
    maven("https://maven.fabricmc.net/")
    maven("https://maven.coolerpromc.com/releases/") { content { includeGroup("com.coolerpromc.mctest") } }
}
dependencies {
    minecraft("com.mojang:minecraft:26.3")
    implementation("net.fabricmc:fabric-loader:0.20.1")
    implementation("net.fabricmc.fabric-api:fabric-api:0.169.0+26.3")
    runtimeOnly("com.coolerpromc.mctest:mctest-fabric-26.3:26.3.0.4") { isTransitive = false }
}
java.toolchain.languageVersion.set(JavaLanguageVersion.of(25))
loom.runs.named("client") {
    vmArg("-Dmctest.port=25599")
    programArgs("--width", "1280", "--height", "720", "--username", "ViewelTester")
}
