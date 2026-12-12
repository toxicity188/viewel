plugins {
    base
    id("dev.yumi.gradle.licenser")
}

license {
    rule(file("LICENSE_HEADER"))
    registerTasks("sources", fileTree(rootDir) {
        include("*/src/*/java/**/*.java", "verification/*/src/*/java/**/*.java", "verification/mctest/*.java")
    })
}
