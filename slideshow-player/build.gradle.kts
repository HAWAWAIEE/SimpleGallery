plugins { id("gallery.compose") }

dependencies {
    api(project(":slideshow-core"))
    api(project(":media"))
    implementation(project(":ui"))
    implementation(libs.androidx.core)
}
