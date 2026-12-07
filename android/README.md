# 차원의 던전 (안드로이드 앱)

Kotlin + Jetpack Compose로 만든 네이티브 안드로이드 앱. 웹뷰를 쓰지 않는다.

- `app/src/main/java/com/looin/dungeon/core/` 게임 규칙(던전 생성, 시야, 길찾기, 턴, 전투, 저장). 안드로이드에 기대지 않는 순수 Kotlin.
- `app/src/main/java/com/looin/dungeon/ui/` 화면(로비=차원의 도서관, 게임, 쓰러짐, 기록).

## 빌드

```bash
cd android
ANDROID_HOME=/path/to/android-sdk ./gradlew testDebugUnitTest assembleRelease
```

APK: `app/build/outputs/apk/release/app-release.apk` (지금은 디버그 키로 서명되어 바로 설치해 볼 수 있다)

## 화면 확인(에뮬레이터 없이)

```bash
SHOTS=1 ./gradlew testDebugUnitTest --tests '*ScreenshotTest*'
```

`app/build/shots/`에 화면 PNG가 남는다.
