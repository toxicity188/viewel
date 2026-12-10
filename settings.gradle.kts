rootProject.name = "viewel"
include("api", "paper", "test-plugin")
dependencyResolutionManagement {
    repositories {
        mavenCentral()
        maven("https://repo.papermc.io/repository/maven-public/")
        maven("https://repo.redlance.org/public") { content { includeGroup("org.redlance.mochafloats") } }
    }
}
