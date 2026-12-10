plugins {
    id("net.fabricmc.fabric-loom") version "1.19.7"
}
repositories {
    mavenCentral()
    maven("https://maven.fabricmc.net/")
    maven("https://maven.coolerpromc.com/releases/") {
        content {
            includeGroup("com.coolerpromc.mctest")
        }
    }
}
val target26_4 = providers.gradleProperty("canvas26_4").isPresent

val game = if (target26_4) "26.4" else "26.3"

dependencies {
    minecraft("com.mojang:minecraft:$game")
    implementation("net.fabricmc:fabric-loader:0.20.1")
    implementation("net.fabricmc.fabric-api:fabric-api:" + if (target26_4) "0.169.3+26.4" else "0.169.0+26.3")
    runtimeOnly("com.coolerpromc.mctest:mctest-fabric-$game:" + if (target26_4) "26.4.0.1" else "26.3.0.4") {
        isTransitive = false
    }
}
java.toolchain.languageVersion.set(JavaLanguageVersion.of(25))
loom.runs.named("client") {
    if (target26_4) {
        runDir("run-26.4")
    }
    val second = providers.gradleProperty("secondRegionClient").isPresent
    if (second) runDir("run-region-second")
    vmArg("-Dmctest.port=" + if (second) "25600" else "25599")
    programArgs("--width", "1280", "--height", "720", "--username", if (second) "ViewelRegion" else "ViewelTester")
}
