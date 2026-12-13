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
        maven("https://repo.papermc.io/repository/maven-public/")
        maven("https://repo.redlance.org/public") {
            content {
                includeGroup("org.redlance.mochafloats")
            }
        }
    }
}
