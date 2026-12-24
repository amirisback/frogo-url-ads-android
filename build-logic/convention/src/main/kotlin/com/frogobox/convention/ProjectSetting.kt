package com.frogobox.convention

object ProjectSetting {

    const val APPLICATION_ID = "com.frogobox.sample"

    // Version App & SDK
    const val VERSION_MAJOR = 1
    const val VERSION_MINOR = 0
    const val VERSION_PATCH = 0

    // Library Publishing Metadata
    const val LIBRARY_NAMESPACE = "com.frogobox.urlads"
    const val LIBRARY_GROUP_ID = "com.github.amirisback"
    const val LIBRARY_ARTIFACT_ID = "frogo-url-ads-android"
    const val LIBRARY_VERSION = "$VERSION_MAJOR.$VERSION_MINOR.$VERSION_PATCH"

    // ---------------------------------------------------------------------------------------------
    // Default Setting - Do Not Change
    // ---------------------------------------------------------------------------------------------

    const val NAMESPACE = "com.frogobox.sample"
    const val PROJECT_MIN_SDK = 24
    const val PROJECT_COMPILE_SDK = 37
    const val PROJECT_COMPILE_SDK_MINOR = 1
    const val PROJECT_TARGET_SDK = PROJECT_COMPILE_SDK

    const val PROJECT_VERSION_CODE = (VERSION_MAJOR * 100) + (VERSION_MINOR * 10) + (VERSION_PATCH * 1)
    const val PROJECT_VERSION_NAME = "$VERSION_MAJOR.$VERSION_MINOR.$VERSION_PATCH"
}
