plugins { id("gallery.compose") }

dependencies {
    api(project(":media"))
    api(project(":playlist"))
    implementation(project(":ui"))
    implementation(libs.androidx.collection)
    implementation(libs.androidx.activity.compose)
}
