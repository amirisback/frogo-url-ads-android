package com.frogobox.convention

object ProjectSetting {

    // Project settings
    const val NAME_APP = "URL Ads Playground"

    const val APPLICATION_ID = "com.frogobox.sample"

    // Version App & SDK
    const val VERSION_MAJOR = 1
    const val VERSION_MINOR = 0
    const val VERSION_PATCH = 0

    // Library Publishing Metadata
    const val LIBRARY_NAMESPACE = "com.frogobox.urlads"
    const val LIBRARY_GROUP_ID = "com.github.amirisback"
    const val LIBRARY_ARTIFACT_ID = "mobile-ads-sdk-url-base"
    const val LIBRARY_VERSION = "$VERSION_MAJOR.$VERSION_MINOR.$VERSION_PATCH"

    // ---------------------------------------------------------------------------------------------
    // Default Setting - Do Not Change
    // ---------------------------------------------------------------------------------------------

    const val NAMESPACE = "com.frogobox.sample"
    const val PROJECT_MIN_SDK = 24
    const val PROJECT_COMPILE_SDK = 37
    const val PROJECT_COMPILE_SDK_MINOR = 1
    const val PROJECT_TARGET_SDK = PROJECT_COMPILE_SDK

    // ---------------------------------------------------------------------------------------------

    const val APP_DOMAIN = "com"
    const val APP_PLAY_CONSOLE = "frogobox"

    // ---------------------------------------------------------------------------------------------

    val APP_NAME = NAME_APP.lowercase().replace(" ", "")
    val PROJECT_APP_ID = "$APP_DOMAIN.$APP_PLAY_CONSOLE.$APP_NAME"

    // ---------------------------------------------------------------------------------------------

    const val PROJECT_VERSION_CODE = (VERSION_MAJOR * 100) + (VERSION_MINOR * 10) + (VERSION_PATCH * 1)
    const val PROJECT_VERSION_NAME = "$VERSION_MAJOR.$VERSION_MINOR.$VERSION_PATCH"

    // ---------------------------------------------------------------------------------------------

    // Declaration apps name debug mode
    const val DEBUG_ATTRIBUTE = "DEV"
    const val NAME_APP_DEBUG = "$NAME_APP $DEBUG_ATTRIBUTE"

    // Constant Variable
    val NAME_APK = NAME_APP.lowercase().replace(" ", "-")
    val NAME_SETTING_LOWERCASE = NAME_APP.lowercase().replace(" ", "_")
    val NAME_SETTING_UPPERCASE = NAME_APP.uppercase().replace(" ", "_")

}
