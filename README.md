# Simple Gallery

원하는 사진을 골라 랜덤 슬라이드쇼로 돌릴 수 있는 안드로이드 갤러리 앱입니다. Kotlin과 Jetpack Compose로 만들었고 안드로이드 11 이상에서 동작합니다.

## 기능

- **슬라이드쇼**: 사진을 길게 눌러 고르고(끌면 범위 선택) 바로 랜덤 재생하거나, 이름을 붙여 모음으로 저장합니다. 앨범 전체와 모든 사진도 재생할 수 있습니다.
- **제대로 섞는 랜덤**: 한 바퀴에 모든 사진이 한 번씩 나오고, 바퀴마다 다시 섞으며, 같은 사진이 연달아 나오지 않습니다.
- **재생 설정**: 전환 효과 9가지와 랜덤, 표시 시간, 화면 채우기, 진행 막대, 가로 고정.
- **파일 관리**: 고른 사진을 다른 앨범이나 새 앨범으로 이동하거나 복사하고, 삭제한 사진은 휴지통에서 30일 안에 복원합니다.
- **갤러리**: 날짜별 사진 목록(두 손가락으로 크기 조절, 날짜 단위 선택, 빠른 스크롤), 앨범, 확대 보기와 아래쪽 미리보기 줄, 공유, 정보.

앱에는 인터넷 권한이 없습니다. 사진은 기기 밖으로 나가지 않습니다.

### 이동, 복사, 삭제에서 알아 둘 점

- 안드로이드는 다른 앱이 만든 사진을 바꿀 때마다 확인 창을 띄웁니다. 안드로이드 12 이상에서는 메뉴의 **확인 창 없이 이동·삭제**에서 '미디어 관리'를 허용하면 뜨지 않습니다.
- 사진은 `DCIM`과 `Pictures` 아래 앨범으로만 넣을 수 있고, 이동은 같은 저장 공간 안에서만 됩니다. 둘 다 안드로이드의 제한입니다.
- 위치 권한(`ACCESS_MEDIA_LOCATION`)은 복사본에 촬영 위치를 그대로 남기고 확인 창을 생략하는 데에만 씁니다.

## 설치

GitHub에 푸시할 때마다 [Actions](../../actions)에서 APK가 만들어집니다. 원하는 빌드의 **Artifacts**에서 `SimpleGallery-번호`를 내려받아 압축을 풀고 설치하세요.

## 구조

모듈은 책임 하나를 맡는 서브시스템입니다. `public`을 명시한 것만 밖에서 보이고, 구현은 모두 `internal`입니다.

| 모듈 | 책임 | 공개 진입점 |
| --- | --- | --- |
| `app` | 모듈 조립과 화면 이동 | |
| `gallery` | 사진을 둘러보고 고르는 화면 | `PhotoCatalog`, `HomeScreen`, `CollectionScreen`, `ViewerScreen` |
| `slideshow-core` | 슬라이드쇼 정책: 순서, 전환 모양, 설정 스키마. 안드로이드에 의존하지 않는다 | `SlideDeck`, `Transition`, `SlideshowSettings` |
| `slideshow-player` | 그 정책을 안드로이드 화면에서 실행 | `SlideshowScreen`, `SlideshowSettingsStore` |
| `media` | 기기 사진 읽기, 이동·복사·삭제, 권한 | `MediaLibrary`, `PhotoFiles`, `PhotoTable` |
| `playlist` | 사용자가 고른 사진 모음 저장 | `PlaylistStore` |
| `ui` | 테마, 공용 부품, 이미지 디코딩과 캐시 정책 | `GalleryTheme`, `PhotoImages` |
| `infra` | 스레드, 앱 수명 작업, 오류 기록, 설정 파일 저장 | `Infra`, `SettingsFile` |

```
app ─┬─ gallery ──────────┬─ media ──── infra
     │                    ├─ playlist ─ infra
     │                    └─ ui ─────── media
     └─ slideshow-player ─┬─ slideshow-core
                          ├─ media
                          └─ ui
```

지켜야 할 규칙:

- `gallery`와 `slideshow-player`는 서로를 모릅니다. 둘은 `app`에서만 만납니다.
- 화면 사이에는 사진 목록 대신 `PhotoSource`(종류와 id)만 넘깁니다. 큰 선택을 넘기다 앱이 죽는 일을 막습니다.
- `PhotoTable`은 사진마다 객체를 만들지 않고 열별 원시 배열로 저장합니다. 수만 장을 다뤄도 가볍습니다.
- 저장된 모음은 `PhotoCatalog`에서 항상 현재 기기의 사진과 맞춰 봅니다. 지워진 사진이 장수나 재생에 남지 않습니다.
- 파일을 바꾸는 일은 모두 `PhotoFiles`를 거칩니다. 화면은 결과를 직접 반영하지 않고 MediaStore의 변경 알림으로 다시 읽습니다.
- SDK 수준과 자바 버전 같은 빌드 정책은 `build-logic`의 `BuildPolicy` 한 곳에서만 바꿉니다.

## 개발

JDK 21과 Android SDK가 필요합니다.

```bash
./gradlew test lint              # 테스트와 코드 검사
./gradlew :app:assembleRelease   # app/build/outputs/apk/release/app-release.apk
```

### 서명

기본으로는 저장소에 있는 디버그 키(`signing/debug.keystore`)로 서명합니다. 공개된 키이므로 스토어에 올리거나 다른 사람에게 배포할 때는 자신의 키를 쓰세요. 저장소의 Settings > Secrets and variables > Actions에 `SIGNING_KEYSTORE_BASE64`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`를 넣으면 그 키로 서명합니다.

## 라이선스

MIT
