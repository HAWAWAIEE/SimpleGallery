plugins {
    id("com.android.library")
}

android {
    namespace = "${BuildPolicy.NAMESPACE}.${project.name.replace('-', '.')}"
    applyAndroidPolicy(this)
}

// 모듈의 공개 인터페이스는 항상 명시한다. public을 쓰지 않은 선언은 컴파일되지 않는다.
kotlin {
    explicitApi()
}
