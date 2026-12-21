import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    `kotlin-dsl`
}

group = "com.frogobox.urlads.buildlogic"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

tasks.withType<KotlinCompile>().configureEach {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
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
