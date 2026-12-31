plugins { id("gallery.compose") }

dependencies {
    api(project(":media"))
    implementation(libs.coil.compose)
    implementation(libs.coil.gif)
}
