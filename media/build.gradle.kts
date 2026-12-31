plugins { id("gallery.android") }

dependencies {
    api(project(":infra"))
    implementation(libs.androidx.collection)
    implementation(libs.androidx.core)
}
