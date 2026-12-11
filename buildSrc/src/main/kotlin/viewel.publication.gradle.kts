plugins {
    id("viewel.java")
    id("com.vanniktech.maven.publish")
}

mavenPublishing {
    coordinates(group.toString(), "viewel-${project.name}", version.toString())
    configure(com.vanniktech.maven.publish.JavaLibrary(com.vanniktech.maven.publish.JavadocJar.Javadoc()))
    pom {
        name.set("Viewel ${project.name}")
        description.set("Declarative native Minecraft Dialog templates and player sessions.")
        url.set("https://github.com/toxicity188/viewel")
        licenses {
            license {
                name.set("MIT")
                url.set("https://opensource.org/license/mit")
            }
        }
        developers {
            developer {
                id.set("toxicity188")
                name.set("toxicity188")
            }
        }
        scm {
            url.set("https://github.com/toxicity188/viewel")
            connection.set("scm:git:https://github.com/toxicity188/viewel.git")
        }
    }
    if (providers.gradleProperty("release").map(String::toBooleanStrict).getOrElse(false)) {
        publishToMavenCentral()
        signAllPublications()
    }
}

publishing.repositories.maven {
    name = "verification"
    url = rootProject.layout.buildDirectory.dir("verification-repo").get().asFile.toURI()
}
