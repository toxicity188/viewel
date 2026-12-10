rootProject.name = "viewel"
include("api", "resource-pack", "paper", "test-plugin")

dependencyResolutionManagement {
    repositories {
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
