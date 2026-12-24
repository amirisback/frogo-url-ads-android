import com.android.build.api.variant.HostTestBuilder
import com.frogobox.convention.ProjectSetting

plugins {
    alias(libs.plugins.frogobox.android.library)
    `maven-publish`
}

android {
    namespace = ProjectSetting.LIBRARY_NAMESPACE

    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    publishing {
        singleVariant("release") {
            withSourcesJar()
        }
    }
}

androidComponents {
    beforeVariants(selector().withBuildType("release")) { variantBuilder ->
        variantBuilder.hostTests[HostTestBuilder.UNIT_TEST_TYPE]?.enable = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.webkit)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}

publishing {
    publications {
        register<MavenPublication>("release") {
            groupId = ProjectSetting.LIBRARY_GROUP_ID
            artifactId = ProjectSetting.LIBRARY_ARTIFACT_ID
            version = ProjectSetting.LIBRARY_VERSION

            afterEvaluate {
                from(components["release"])
            }
        }
    }
}
