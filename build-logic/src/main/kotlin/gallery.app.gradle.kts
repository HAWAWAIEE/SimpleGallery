plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = BuildPolicy.NAMESPACE
    applyAndroidPolicy(this)
    defaultConfig.targetSdk = BuildPolicy.TARGET_SDK
    buildFeatures.compose = true
}

addComposeDependencies()
