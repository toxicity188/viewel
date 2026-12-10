plugins {
    id("viewel.publication")
}
dependencies {
    api(project(":api"))
    compileOnly(if (providers.gradleProperty("mctest26_3").isPresent) libs.clientTestPaper else libs.paper)
}
