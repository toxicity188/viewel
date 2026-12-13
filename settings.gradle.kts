rootProject.name = "viewel"
include("api", "resource-pack", "paper", "test-plugin")

dependencyResolutionManagement {
    repositories {
        for (project in listOf("itemel", "lexel", "gaml")) {
            val repository = maven("https://maven.pkg.github.com/toxicity188/$project") {
                credentials {
                    username = providers.environmentVariable("GITHUB_USERNAME").orNull
                    password = providers.environmentVariable("GITHUB_TOKEN").orNull
                }
            }
            exclusiveContent {
                forRepositories(repository)
                filter { includeGroup("io.github.toxicity188.$project") }
            }
        }
        mavenCentral()
        maven("https://repo.tcoded.com/releases") {
            content {
                includeGroup("com.tcoded")
            }
        }
        maven("https://mvn.wesjd.net/") {
            content {
                includeGroup("net.wesjd")
            }
        }
        maven("https://repo.papermc.io/repository/maven-public/")
        maven("https://repo.redlance.org/public") {
            content {
                includeGroup("org.redlance.mochafloats")
            }
        }
    }
}
