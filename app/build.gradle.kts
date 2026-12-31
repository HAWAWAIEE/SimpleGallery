plugins {
    id("gallery.app")
    id("gallery.serialization")
}

/** CI가 넘겨주는 배포용 서명 값. 없으면 저장소의 디버그 키로 서명한다. */
fun secret(name: String): String? = providers.environmentVariable(name).orNull?.takeIf { it.isNotBlank() }

android {
    defaultConfig {
        applicationId = BuildPolicy.NAMESPACE
        versionCode = secret("VERSION_CODE")?.toInt() ?: 1
        versionName = "2.0.${secret("VERSION_CODE") ?: "0-dev"}"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        // 빌드 서버마다 키가 달라지면 새 APK가 기존 앱 위에 설치되지 않는다. 그래서 디버그 키를 고정한다.
        getByName("debug") {
            storeFile = rootProject.file("signing/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        secret("SIGNING_KEYSTORE")?.let { path ->
            create("release") {
                storeFile = file(path)
                storePassword = secret("SIGNING_STORE_PASSWORD")
                keyAlias = secret("SIGNING_KEY_ALIAS")
                keyPassword = secret("SIGNING_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }
}

dependencies {
    implementation(project(":gallery"))
    implementation(project(":slideshow-player"))
    implementation(project(":ui"))
    implementation(libs.androidx.core)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)

    testImplementation(libs.androidx.test.runner)
    testImplementation(libs.coil.compose)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
