#!/usr/bin/env bash
# 에뮬레이터에서 테스트를 돌리고, 성공 여부와 관계없이 화면 사진을 꺼내 온다.
set -u
app=io.github.hawawaiee.simplegallery

./gradlew :app:connectedDebugAndroidTest
result=$?
if [ $result -ne 0 ]; then
  # 실패 이유를 로그에서 바로 볼 수 있게 한다.
  grep -hA 25 '<failure' -r app/build/outputs/androidTest-results --include='*.xml'
fi
mkdir -p screenshots
for file in $(adb shell ls /sdcard/Download/ | tr -d '\r' | grep '^shot_'); do
  adb pull "/sdcard/Download/$file" screenshots/
done

# 실제로 배포하는 APK는 코드가 축소되어 테스트용 APK와 다르다. 설치해서 켜지는지 따로 확인한다.
adb uninstall "$app" > /dev/null 2>&1
adb install app/build/outputs/apk/release/app-release.apk || exit 1
adb shell pm grant "$app" android.permission.READ_MEDIA_IMAGES
adb logcat -c
adb shell am start -W -n "$app/.MainActivity"
sleep 10
adb exec-out screencap -p > screenshots/release.png
if ! adb shell pidof "$app" > /dev/null; then
  echo "배포용 APK가 실행 직후 종료됨"
  adb logcat -d -b crash
  exit 1
fi
exit $result
