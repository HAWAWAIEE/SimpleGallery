plugins { id("gallery.compose") }

dependencies {
    api(project(":slideshow-core"))
    api(project(":media"))
    implementation(project(":ui"))
    implementation(libs.androidx.datastore)
    implementation(libs.androidx.core)
}
