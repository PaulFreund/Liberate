import groovy.json.JsonSlurper

plugins {
    id("com.android.application") version "9.3.1"
}

android {
    namespace = "app.paulfreund.liberate"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.paulfreund.liberate"
        minSdk = 33
        targetSdk = 36
        versionCode = 12
        versionName = "1.0.0"

        // A standalone Android checkout can still be built without the Chromium extension directory.
        val manifest = rootProject.layout.projectDirectory.file("../chromium/manifest.json")
        providers.fileContents(manifest).asText.orNull?.let { json ->
            val extensionVersion = (JsonSlurper().parseText(json) as Map<*, *>)["version"]
            check(extensionVersion == versionName) {
                "Liberate version mismatch (Chromium $extensionVersion, Android $versionName)"
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20260522")
}
