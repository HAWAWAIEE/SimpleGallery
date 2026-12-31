plugins {
    id("gallery.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android.buildFeatures.compose = true

addComposeDependencies()
