plugins {
    alias(libs.plugins.frogobox.android.library)
    `maven-publish`
}

android {
    namespace = "com.frogobox.frogolib"

    publishing {
        singleVariant("release") {
            withSourcesJar()
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    testImplementation(libs.junit)
}

publishing {
    publications {
        register<MavenPublication>("release") {
            groupId = "com.github.frogobox"
            artifactId = "kick-start-library"
            version = "0.0.1"

            afterEvaluate {
                from(components["release"])
            }
        }
    }
}
