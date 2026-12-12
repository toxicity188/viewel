rootProject.name = "viewel-consumer"

dependencyResolutionManagement {
    versionCatalogs {
        create("libs") {
            from(files("../../gradle/libs.versions.toml"))
        }
    }
    repositories {
        maven("../../build/verification-repo") {
            if (providers.gradleProperty("pomOnly").isPresent) {
                metadataSources {
                    mavenPom()
                    ignoreGradleMetadataRedirection()
                }
            }
            content {
                includeGroup("io.github.toxicity188.viewel")
            }
        }
        mavenCentral()
        maven("https://repo.papermc.io/repository/maven-public/")
        maven("https://repo.redlance.org/public") {
            content {
                includeGroup("org.redlance.mochafloats")
            }
        }
    }
}
