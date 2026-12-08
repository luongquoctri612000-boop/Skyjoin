plugins {
    alias(libs.plugins.fabric.loom)
}

group = "com.skyjoin"
version = "0.1.0"

base {
    archivesName = "skyjoin"
}

repositories {
    maven {
        name = "meteor-maven"
        url = uri("https://maven.meteordev.org/releases")
    }
    maven {
        name = "meteor-maven-snapshots"
        url = uri("https://maven.meteordev.org/snapshots")
    }
    mavenCentral()
}

dependencies {
    minecraft(libs.minecraft)
    mappings(variantOf(libs.yarn) { classifier("v2") })
    modImplementation(libs.fabric.loader)
    modImplementation(libs.meteor.client)
}

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

tasks {
    processResources {
        val v = project.version.toString()
        inputs.property("version", v)
        filesMatching("fabric.mod.json") {
            expand(mapOf("version" to v))
        }
    }
    withType<JavaCompile> {
        options.encoding = "UTF-8"
        options.release = 21
    }
}
