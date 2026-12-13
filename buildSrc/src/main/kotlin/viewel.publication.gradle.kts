import com.vanniktech.maven.publish.JavaLibrary
import com.vanniktech.maven.publish.JavadocJar

plugins {
    id("viewel.java")
    id("com.vanniktech.maven.publish")
}

val repositoryUrl = "https://github.com/toxicity188/viewel"

mavenPublishing {
    coordinates(group.toString(), "viewel-${project.name}", version.toString())
    configure(JavaLibrary(JavadocJar.Javadoc()))
    pom {
        name.set("Viewel ${project.name}")
        description.set("The ${project.name} module of Viewel, a declarative Minecraft UI framework.")
        inceptionYear.set("2026")
        url.set(repositoryUrl)
        licenses {
            license {
                name.set("MIT License")
                url.set("https://opensource.org/license/mit")
                distribution.set("repo")
            }
        }
        developers {
            developer {
                id.set("toxicity188")
                name.set("toxicity188")
                url.set("https://github.com/toxicity188")
            }
        }
        scm {
            url.set(repositoryUrl)
            connection.set("scm:git:$repositoryUrl.git")
            developerConnection.set("scm:git:ssh://git@github.com/toxicity188/viewel.git")
        }
    }
}

if (providers.gradleProperty("release").map(String::toBooleanStrict).getOrElse(false)) {
    // mavenPublishing {
    //     publishToMavenCentral()
    //     signAllPublications()
    // }
    publishing.repositories.maven {
        name = "GitHubPackages"
        url = uri("https://maven.pkg.github.com/toxicity188/viewel")
        credentials {
            username = providers.environmentVariable("GITHUB_USERNAME").orNull
            password = providers.environmentVariable("GITHUB_TOKEN").orNull
        }
    }
}

publishing.repositories.maven {
    name = "verification"
    url = rootProject.layout.buildDirectory.dir("verification-repo").get().asFile.toURI()
}
