plugins {
    `kotlin-dsl`
}

group = "com.frogobox.kickstartlibrary.buildlogic"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.kotlin.gradlePlugin)
    compileOnly(libs.compose.gradlePlugin)
}

gradlePlugin {
    plugins {
        register("androidApplication") {
            id = "frogobox.android.application"
            implementationClass = "com.frogobox.convention.AndroidApplicationConventionPlugin"
        }
        register("androidLibrary") {
            id = "frogobox.android.library"
            implementationClass = "com.frogobox.convention.AndroidLibraryConventionPlugin"
        }
        register("androidCompose") {
            id = "frogobox.android.compose"
            implementationClass = "com.frogobox.convention.AndroidComposeConventionPlugin"
        }
    }
}
