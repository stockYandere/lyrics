# 가사 메모장 (Android)

안드로이드 6.0 이상용 네이티브 Java 앱. 외부 라이브러리, 인터넷 권한, 로그인 없음.

- 목록의 빈 공간 또는 새 문서 버튼을 터치하면 즉시 생성.
- 제목과 가사를 별도로 저장. 가사는 줄바꿈, 빈 줄, 앞뒤 공백을 정리하지 않고 그대로 저장.
- 전체 복사: 제목 제외, 가사만 복사. 전체 붙여넣기: 기존 가사를 즉시 교체. 기존 가사가 삭제되므로 주의.
- 자동 저장, 제목/가사 검색, 길게 눌러 삭제(확인 포함), 다크모드.
- 앱 내부 저장소 사용. 앱 삭제 시 메모가 삭제됨. 백업/복원 기능 없음.

## APK 빌드

현재 작업 환경에는 Android SDK와 Gradle이 없어 APK 빌드 및 실기기 테스트를 하지 못했습니다.

### GitHub Actions
1. 새 저장소를 생성하고 압축을 푼 프로젝트 내용 전체(.github 폴더 포함)를 main에 커밋합니다.
2. Actions > Build Android APK 실행을 열거나 Run workflow로 수동 실행합니다.
3. 성공한 실행의 Artifacts에서 LyricsNote-APK를 내려받고 압축을 풀어 app-debug.apk를 설치합니다.

### 로컬
JDK 17, Gradle 8.9, Android SDK 35 설치 후 프로젝트 루트에서 `gradle :app:assembleDebug` 실행.
Android Studio에서 프로젝트 루트를 열어 빌드하는 방법도 가능합니다.
결과: `app/build/outputs/apk/debug/app-debug.apk`.
디버그 서명 APK이며, 다른 환경에서 재빌드하면 서명이 달라질 수 있습니다. 기존 메모를 유지하려면 동일한 서명으로 업데이트해야 합니다.
