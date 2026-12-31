# Android용 Driver Driver

[English](en.md) · [Español](es.md) · [Português (Brasil)](pt-BR.md) · [Français](fr.md) · [Deutsch](de.md) · [Italiano](it.md) · [日本語](ja.md) · [简体中文](zh-Hans.md) · **한국어** · [Bahasa Indonesia](id.md) · [Русский](ru.md)

에뮬레이터에서 쓸 GPU 드라이버를 찾고, GitHub 개발자의 새 버전을 확인하고, 게임마다 잘 맞았던 버전을 기록할 수 있어요. 드라이버를 가져올 수 있는 에뮬레이터라면 스마트폰, 태블릿, 휴대용 게임기, Android TV에서 사용할 수 있어요.

**[최신 APK 다운로드](https://github.com/chosen-man/driver-driver/releases/latest)** · [GitHub](../../README.md) · [v0.9.5](https://github.com/chosen-man/driver-driver/releases/tag/v0.9.5)

> APK로 Driver Driver를 설치하고 에뮬레이터에서는 ZIP 또는 ADPKG 파일을 선택하세요.

## 드라이버를 바꿔야 하나요?

화면에 이상이 없고 게임이 잘 돌아간다면 시스템 드라이버를 그대로 쓰세요. 텍스처가 사라지거나 게임이 자꾸 종료된다면 다른 드라이버가 도움이 될 수 있어요. 먼저 에뮬레이터에서 외부 드라이버를 지원하는지 확인하세요. Turnip은 일부 Qualcomm Adreno GPU용이에요. Mali에서는 Adreno용 파일을 사용하지 마세요.

## 게임 하나로 테스트하기

1. GitHub의 **Assets**에서 **.apk** 파일을 받아 설치하세요. 앱은 Android 8 이상에서 동작해요. 일부 드라이버는 더 최신 버전이 필요해요. 루팅이나 GitHub 계정은 필요 없어요.
2. 지구본을 눌러 언어를 고르세요. 처음이라면 <strong>간편</strong> 모드로 시작하고, 버전을 비교하거나 개발자를 팔로우하려면 <strong>고급</strong> 모드를 선택하세요. 나중에 <strong>설정 → 화면 → 언어</strong> 메뉴에서 언어를 바꿀 수 있어요.

<img src="images/ko-mode.png" alt="스마트폰의 모드 선택 화면" width="210">

<strong>고급</strong> 모드의 안내에 따라 <strong>개발자</strong>를 열고 팔로우할 개발자를 선택한 뒤 <strong>완료</strong>를 누르세요.

3. 에뮬레이터에서 열 수 있는 폴더를 고르세요. Android 10 이상에서 <strong>다운로드 → Driver Driver</strong>를 선택하면 개발자별로 파일이 저장돼요. 폴더 선택 화면이 지원되면 문서 폴더 안에 새 폴더를 만들어도 돼요.
4. GPU 모델과 개발자의 설명을 확인하세요. 지원 여부가 불확실하면 시스템 드라이버를 유지하세요. 호환된다면 ZIP 또는 ADPKG 파일 하나를 내려받고 압축을 풀지 마세요.

<img src="images/ko-home.png" alt="휴대용 게임기에서 GPU에 맞춰 필터링한 목록" width="710">

## 드라이버를 시험해 보고 필요하면 이전 버전으로 돌아가기

다운로드를 마치면 <strong>설치 단계 보기</strong>를 누르세요. 고급 모드에서는 <strong>내 드라이버 → 설치 가이드</strong>를 여세요. 현재 드라이버를 적어 두세요. 에뮬레이터에서 게임의 그래픽 설정을 열고 **GPU 드라이버** 또는 **Driver manager** 메뉴에서 파일을 가져와 선택하세요. 게임을 다시 시작한 뒤 같은 장면을 비교해 보세요.

게임별로 드라이버를 선택할 수 없다면 에뮬레이터의 전체 그래픽 설정을 확인하세요. 여기서 설정을 바꾸면 다른 게임에도 영향을 줄 수 있어요.

<img src="images/ko-install.png" alt="에뮬레이터를 열기 전에 폴더와 파일 이름 확인" width="710">

결과가 더 나쁘면 게임을 종료하고 **시스템**, **기본값** 또는 이전에 잘 작동한 드라이버를 선택한 뒤 다시 실행하세요. Android 시스템 드라이버는 그대로 유지돼요.

<img src="images/ko-recover.png" alt="마지막으로 작동했던 드라이버로 돌아가는 방법" width="710">

## 개발자의 새 버전 확인하기

<strong>고급</strong> 모드에서 안내를 마치거나 <strong>건너뛰기</strong>를 누르세요. <strong>드라이버 → 개발자 → 직접 추가</strong>를 열고 설명이 나오면 <strong>계속</strong>을 누르세요. GitHub 공개 저장소 주소나 `소유자/저장소`를 입력한 뒤 <strong>출처 추가</strong>를 선택하세요. <strong>Releases</strong>에서 드라이버 파일을 고르세요. GitHub에서 자동으로 만든 소스 코드 압축 파일은 건너뛰세요.

## [Eden Autopilot(베타)](../eden-preview.md)

<strong>고급 → 게임 → Eden Autopilot(베타)</strong>

이 기능은 선택 사항입니다. Android 11 이상과 Android용 Eden 0.2.1 표준 버전이 필요합니다. 사용자가 허용하면 Driver Driver가 드라이버 ZIP 파일을 검증하고 복사합니다. 게임별 드라이버는 Eden에서 직접 선택하세요. 문제가 생기면 벌레 아이콘을 누르세요.

<img src="images/ko-autopilot.png" alt="Eden Autopilot(베타) · Autopilot 사용해 보기 · 나중에 · 문제 신고" width="710">

**[문제 신고](https://github.com/chosen-man/driver-driver/issues/new)** · GPU, Android 버전, 에뮬레이터, 게임 이름과 드라이버 파일명을 알려 주세요. 인증 코드, 개인 정보와 개인 파일은 제외해 주세요.
