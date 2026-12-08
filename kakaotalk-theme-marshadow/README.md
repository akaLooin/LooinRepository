# 마샤도 그림자 — 카카오톡 안드로이드 테마

마샤도처럼 어둠 속에 숨은 그림자 + 초록 영혼 불꽃 느낌의 다크 테마입니다.

![미리보기](preview.png)

## 설치

1. `release/marshadow-kakaotalk-theme.apk` 를 폰으로 받아 설치합니다. (출처를 알 수 없는 앱 설치 허용 필요)
2. 설치한 **마샤도 테마** 앱을 열고 **테마 적용하기**를 누릅니다.
   또는 카카오톡 → 설정 → 화면 → 테마 에서 고릅니다.

## 색

| 역할 | 색 |
|---|---|
| 배경 (밤그림자) | `#121317` / 채팅방 `#16181C` / 잠금화면 `#0E0F12` |
| 글자 | 이름 `#ECEEF2`, 마지막 메시지 `#9EA3AD`, 상태메시지 `#7D828C` |
| 포인트 (영혼 불꽃) | `#7CF2A4` |
| 보낸 말풍선 | 그림자 초록 `#1F3A2C` + 초록 테두리, 글자 `#EAFFF1` |
| 받은 말풍선 | 연기 회색 `#262930`, 글자 `#E6E7EA` |

색은 `app/src/main/theme/values/colors.xml` 에서 바꿀 수 있어요.

## 내 마샤도 그림으로 바꾸기

`my-images/` 폴더에 `splash.png`, `profile.png`, `icon.png` 를 넣고 다시 빌드하세요. 자세한 건 [my-images/README.md](my-images/README.md).

## 빌드

이미지(탭 아이콘, 말풍선 9-patch, 잠금화면 불꽃, 스플래시 등)는 `tools/generate_assets.py` 가 빌드할 때 자동으로 그립니다.

```bash
# Android SDK, JDK 17, Python3 + Pillow 필요
gradle assembleRelease        # 또는 ./gradlew assembleRelease
# 결과: app/build/outputs/apk/release/app-release.apk
```

- 패키지 이름: `com.kakao.talk.theme.marshadow`
- 서명: 저장소에 들어 있는 `theme-signing.keystore` (비밀번호 `marshadow`). 어디서 빌드해도 같은 서명이라 덮어쓰기 설치가 됩니다. 이 테마 전용 키이니 다른 앱에 쓰지 마세요.

## 참고

- 카카오 공식 안드로이드 테마 샘플(어피치 테마)의 구조를 따릅니다.
- 마샤도와 포켓몬은 Nintendo / Creatures / GAME FREAK / The Pokémon Company의 상표입니다. 이 테마는 개인용 팬메이드이며, 기본 그래픽은 공식 일러스트를 쓰지 않고 새로 그린 것입니다.
