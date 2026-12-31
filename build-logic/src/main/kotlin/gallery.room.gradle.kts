plugins {
    id("gallery.android")
    id("com.google.devtools.ksp")
}

// 스키마를 파일로 내보내 DB 구조 변경이 코드 리뷰에 드러나게 한다.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.lib("androidx-room-runtime"))
    ksp(libs.lib("androidx-room-compiler"))
}
