import com.android.build.api.dsl.CommonExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.getByType

/** SDK 수준, 자바 버전, 테스트 구성처럼 모든 모듈이 지켜야 하는 빌드 정책의 단일 관리 지점. */
object BuildPolicy {
    const val COMPILE_SDK = 37
    const val COMPILE_SDK_MINOR = 2
    const val MIN_SDK = 30
    const val TARGET_SDK = 36
    const val NAMESPACE = "io.github.hawawaiee.simplegallery"
    val JAVA = JavaVersion.VERSION_17
}

internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

internal fun VersionCatalog.lib(alias: String) = findLibrary(alias).get()

internal fun Project.applyAndroidPolicy(android: CommonExtension) {
    android.compileSdk {
        version = release(BuildPolicy.COMPILE_SDK) { minorApiLevel = BuildPolicy.COMPILE_SDK_MINOR }
    }
    android.defaultConfig.minSdk = BuildPolicy.MIN_SDK
    android.compileOptions.sourceCompatibility = BuildPolicy.JAVA
    android.compileOptions.targetCompatibility = BuildPolicy.JAVA
    android.testOptions.unitTests.isIncludeAndroidResources = true
    android.lint.warningsAsErrors = false
    android.lint.abortOnError = true

    dependencies {
        add("testImplementation", libs.lib("junit"))
        add("testImplementation", libs.lib("robolectric"))
        add("testImplementation", libs.lib("coroutines-test"))
        add("testImplementation", libs.lib("androidx-test-core"))
        add("testImplementation", libs.lib("androidx-test-junit"))
    }
}

internal fun Project.addComposeDependencies() {
    dependencies {
        val bom = platform(libs.lib("compose-bom"))
        add("implementation", bom)
        add("implementation", libs.lib("compose-ui"))
        add("implementation", libs.lib("compose-foundation"))
        add("implementation", libs.lib("compose-material3"))
        add("implementation", libs.lib("androidx-lifecycle-runtime-compose"))
        add("implementation", libs.lib("androidx-lifecycle-viewmodel-compose"))
        add("testImplementation", bom)
        add("testImplementation", libs.lib("compose-ui-test"))
        add("debugImplementation", bom)
        add("debugImplementation", libs.lib("compose-ui-test-manifest"))
    }
}
