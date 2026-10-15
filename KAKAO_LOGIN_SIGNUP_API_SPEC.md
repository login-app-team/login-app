# LITCUT 카카오 로그인·회원가입 API 명세서

작성일: 2026-10-15  
기준: `LITCUT_Backend_qa_ott_genre` / `qa/ott-genre`의 현재 구현

이 문서는 구현 코드 기준의 프론트엔드 연동 계약이다. 배포 완료, 실제 DB 적용,
실제 카카오 인증 성공을 의미하지 않는다. JSON의 `<...>` 값은 설명용 자리표시자이며
실제 토큰이 아니다. ID와 닉네임도 예시 데이터이다.

## 1. Base URL 및 인증 모드

### 접속 주소 설정

현재 사용 가능한 배포 주소는 이 문서에서 확정하지 않는다. 백엔드 담당자가
검증해 전달한 환경별 주소를 사용한다.

| 구분 | 설정 방법 |
| --- | --- |
| 문서 내 Base URL | `https://<승인된-서버-호스트>/api/` |
| Android 설정 이름 | `LITCUT_API_BASE_URL` |
| Android 설정 우선순위 | 환경변수 → Gradle property → Git 제외 `auth.local.properties` |
| 설정 반영 | 앱을 다시 빌드해야 함 |
| URL 형식 | 끝에 `/api/` 포함. 인증정보·query·fragment 없는 HTTPS URL |
| 로컬 개발 예외 | Android debug의 localhost / 127.0.0.1 / 10.0.2.2만 HTTP 허용 |

Android Retrofit에는 Base URL 뒤에 `auth/social/kakao`처럼 상대 경로를 붙인다.
`/api/`를 중복하지 않는다. 예를 들어 문서의 `/api/auth/social/kakao`는
Base URL 기준 `auth/social/kakao`이다. 기존 앱의 공개 콘텐츠용 HTTP 대체 주소를
인증 서버가 준비되었다는 근거로 사용하지 않는다.

백엔드 `PORT`·`HOST`는 수신 주소 설정이고, `PUBLIC_BASE_URL`은 시작 로그와
안내 링크에 사용된다. 이것만으로 도메인·HTTPS·프록시·배포가 구성되는 것은 아니다.

### 서버 인증 모드

- 아래 5개 API는 `AUTH_MODE=jwt`에서 사용한다.
- `AUTH_MODE=qa` 또는 기본값 `disabled`에서는 `/api/auth/*`가
  `503 AUTH_DISABLED`를 반환한다.
- JWT 필수 비밀키 누락·잘못된 설정은 서버 시작을 거부할 수 있다.
  이 경우 HTTP 오류 응답 자체를 받을 수 있다고 가정하지 않는다.
- QA 임시 Bearer 토큰, 카카오 access token, 백엔드 access token은 별개이다.
  인증 실패 후 다른 종류의 토큰으로 자동 전환하지 않는다.

## 2. API 목록 및 공통 헤더

| Method | Endpoint | 백엔드 access token 필요 | 성공 HTTP |
| --- | --- | --- | --- |
| POST | `/api/auth/social/kakao` | 아니오 | 200: 로그인 또는 가입 필요 |
| POST | `/api/auth/social/signup` | 아니오. 가입 전용 토큰은 Body로 전달 | 201 |
| POST | `/api/auth/token/refresh` | 아니오. refresh token은 Body로 전달 | 200 |
| POST | `/api/auth/logout` | 예 | 200 |
| GET | `/api/auth/me` | 예 | 200 |

POST JSON 요청 헤더:

```http
Content-Type: application/json
```

인증이 필요한 API의 추가 헤더:

```http
Authorization: Bearer <BACKEND_ACCESS_TOKEN>
```

현재 미들웨어는 `Bearer ` 표기를 검사한다. 토큰을 query, URL, 로그에 넣지 않는다.
카카오 교환·가입·refresh 요청은 백엔드 Authorization 헤더 없이 호출할 수 있다.
해당 헤더를 보내더라도 이 세 API의 신원 확인 수단을 대신하지 않는다.
인증 API 응답에는 `Cache-Control: no-store`가 설정된다.

## 3. 공통 세션 응답

기존 회원의 카카오 로그인, 회원가입 완료, refresh 성공 시 동일한 구조를 사용한다.
성공 응답에 최상위 `success`, `data`, `requiresSignup: false` 필드는 추가되지 않는다.

```json
{
  "accessToken": "<BACKEND_ACCESS_TOKEN>",
  "refreshToken": "<BACKEND_REFRESH_TOKEN>",
  "tokenType": "Bearer",
  "expiresIn": 900,
  "user": {
    "id": "7",
    "nickname": "리트컷사용자"
  }
}
```

| 필드 | 자료형 | 의미 |
| --- | --- | --- |
| `accessToken` | string | 백엔드 발급 JWT. 보호 API의 Bearer 값 |
| `refreshToken` | string | 다음 세션 갱신 요청에 사용할 불투명 토큰 |
| `tokenType` | string | 현재 값은 `Bearer` |
| `expiresIn` | integer | access token 유효기간(초). 기본 900, 환경 설정에 따라 달라짐 |
| `user.id` | string | 내부 사용자 ID. 카카오 사용자 ID가 아님 |
| `user.nickname` | string | 서버에 저장된 닉네임 |

토큰 값에서 사용자 프로필을 임의로 복원하지 않는다. 세션 응답의 사용자 정보를
사용하고, 유효성은 서버 인증 결과로 판단한다. `refreshToken`은 JWT가 아니며
디코딩해서 사용하지 않는다.

## 4. POST /api/auth/social/kakao

카카오 SDK로 받은 카카오 access token을 백엔드에 전달한다. 백엔드는 카카오
토큰 정보의 앱 ID·만료 여부와 사용자 정보의 ID 일치를 확인한 후 분기한다.

### 요청

헤더: `Content-Type: application/json`. 백엔드 Bearer 불필요.

```json
{
  "accessToken": "<KAKAO_ACCESS_TOKEN>"
}
```

| 필드 | 필수 | 자료형 | 검증 |
| --- | --- | --- | --- |
| `accessToken` | 예 | string | 빈 값 불가, 공백 문자 포함 불가, 길이 8192 이하 |

`userId`, 카카오 사용자 ID, 닉네임을 클라이언트가 지정해 로그인하는 계약은 아니다.

### 기존 연결 회원: 200

[공통 세션 응답](#3-공통-세션-응답)을 반환한다. 내부 계정이 ACTIVE이고
소프트 삭제되지 않은 경우에만 세션을 발급한다.

### 신규 카카오 사용자: 200

```json
{
  "requiresSignup": true,
  "socialSignupToken": "<SOCIAL_SIGNUP_TOKEN>",
  "expiresIn": 600,
  "requiredFields": [
    "nickname"
  ]
}
```

| 필드 | 자료형 | 의미 |
| --- | --- | --- |
| `requiresSignup` | boolean | `true`이면 아직 로그인 완료가 아님 |
| `socialSignupToken` | string | 확인된 소셜 신원에 연결된 일회용 회원가입 토큰 |
| `expiresIn` | integer | 가입 토큰 유효기간(초). 기본 600, 서버 설정에 따라 달라짐 |
| `requiredFields` | string[] | 현재 구현은 `["nickname"]` |

이 응답에는 access token·refresh token·user가 없다. 가입 전용 토큰을 짧게 보관하고
닉네임 입력 화면으로 이동한다. 홈 진입이나 보호 API 호출은 허용하지 않는다.
이 단계에서는 사용자 생성이 완료되지 않았다.

### 주요 오류

- `401 INVALID_SOCIAL_CREDENTIAL`: 입력 토큰 누락·자료형/형식 오류, 카카오에서 거부,
  앱 ID 불일치, 만료 정보 또는 사용자 ID 검증 실패.
- `401 INVALID_LOGIN`: 연결 계정이 비활성·삭제 상태이거나 내부 ID가 부적합함.
- `503 SOCIAL_NOT_CONFIGURED`: 카카오 앱 ID 설정 누락.
- `503 SOCIAL_PROVIDER_UNAVAILABLE`: 카카오 5xx, 네트워크·타임아웃·응답 파싱 실패 등.
- 공통 `429`, `503 AUTH_DISABLED`, `500`은 아래 오류 표 참조.

## 5. POST /api/auth/social/signup

카카오 교환에서 받은 `socialSignupToken`과 닉네임으로 내부 사용자 생성,
소셜 계정 연결, 서버 세션 발급을 완료한다.

### 요청

헤더: `Content-Type: application/json`. 백엔드 Bearer 불필요.

```json
{
  "socialSignupToken": "<SOCIAL_SIGNUP_TOKEN>",
  "nickname": "리트컷사용자"
}
```

| 필드 | 필수 | 자료형 | 검증·기본 처리 |
| --- | --- | --- | --- |
| `socialSignupToken` | 예 | string | 서버가 발급한 값을 그대로 전달. 현재 형식은 43자리 `[A-Za-z0-9_-]` |
| `nickname` | 예 | string | 앞뒤 공백 제거 후 1~100 길이. 제어문자 불가. 중복 불가 |
| `name` | 아니오 | string 또는 null | 생략/null이면 null. 문자열이면 trim 후 1~100 길이, 제어문자 불가 |
| `birthDate` | 아니오 | string 또는 null | 생략/null이면 null. `YYYY-MM-DD`, 실제 날짜, 1900-01-01부터 한국 시간 오늘까지 |
| `gender` | 아니오 | string 또는 null | 생략/null이면 null. `MALE`, `FEMALE`, `OTHER`, `UNSPECIFIED` 중 하나 |

문자열 길이 검증은 JavaScript `length` 기준이며 UTF-16 코드 단위로 센다.
따라서 이모지 수와 길이가 일치하지 않을 수 있다. 제어문자는 U+0000~001F, U+007F이다.

선택 필드를 사용하는 예시:

```json
{
  "socialSignupToken": "<SOCIAL_SIGNUP_TOKEN>",
  "nickname": "리트컷사용자",
  "name": null,
  "birthDate": "2000-01-01",
  "gender": "UNSPECIFIED"
}
```

소셜 가입에는 이메일·비밀번호·전화번호·SMS 인증이 필수가 아니다.
현재 이 경로는 전달된 `phone`을 신뢰하지 않으며 저장 전화번호와 비밀번호는 null이다.
임의의 추가 필드를 저장해 주는 계약이 아니므로 명시된 필드만 전송한다.
기존 이메일/전화번호 계정과 자동 병합하지 않는다.

### 성공: 201

[공통 세션 응답](#3-공통-세션-응답)을 반환한다. 세션을 저장한 뒤 홈으로 이동한다.
`socialSignupToken`을 폐기하고 다시 사용하지 않는다.

가입 토큰은 유효기간 내 한 번만 성공적으로 소비할 수 있다. 닉네임 중복 등으로
트랜잭션이 실패하면 토큰 소비도 롤백된다. 따라서 `409 NICKNAME_UNAVAILABLE`일 때는
만료되지 않은 같은 토큰으로 닉네임을 바꿔 재시도할 수 있다. 가입 응답이 유실되어
성공 여부가 불명확하면 임의 세션을 만들지 말고 카카오 로그인부터 다시 시작한다.

### 주요 오류

- `400 INVALID_NICKNAME`, `INVALID_NAME`, `INVALID_BIRTH_DATE`, `INVALID_GENDER`.
- `401 INVALID_TOKEN`: 가입 토큰이 누락되거나 형식이 잘못됨.
- `401 INVALID_SOCIAL_GRANT`: 형식은 맞지만 서버에 없거나 만료·사용 완료된 가입 토큰.
- `409 NICKNAME_UNAVAILABLE`: 닉네임이 이미 사용 중임.
- `409 ACCOUNT_CONFLICT`: DB 중복 키 충돌. 닉네임 충돌이라고 단정하지 않는다.

입력 검증 순서에 따라 닉네임 오류가 가입 토큰 오류보다 먼저 반환될 수 있다.
가입 토큰 만료·소비 오류면 카카오 로그인으로 돌아가 새 가입 토큰을 받는다.

## 6. POST /api/auth/token/refresh

현재 refresh token을 한 번 사용해 다음 refresh token과 access token을 발급한다.
access token이 만료되어도 호출할 수 있다.

### 요청

헤더: `Content-Type: application/json`. 백엔드 Bearer 불필요.

```json
{
  "refreshToken": "<BACKEND_REFRESH_TOKEN>"
}
```

| 필드 | 필수 | 자료형 | 검증 |
| --- | --- | --- | --- |
| `refreshToken` | 예 | string | 서버 발급 값을 그대로 사용. 현재 형식은 43자리 `[A-Za-z0-9_-]` |

### 성공: 200

[공통 세션 응답](#3-공통-세션-응답)을 반환한다. **새 refresh token으로 기존 값을
즉시 교체한다.** 성공 전에 사용하던 refresh token은 다시 보내지 않는다.

- 세션·refresh 수명 기본값은 로그인/가입 시점부터 30일이다. 응답에 refresh 만료
  시각 필드는 없다. refresh 성공으로 원래 세션 만료 시각이 연장되지는 않는다.
- access token 수명은 응답의 `expiresIn`을 사용한다.
- 이미 사용된 refresh token의 재사용을 감지하면 해당 세션을 폐기한다.
  이 세션에서 발급된 access token과 최신 refresh token도 거부된다.
- 클라이언트는 refresh를 직렬화하고, 동시에 만료된 여러 API 요청이 각각 refresh를
  실행하지 않도록 하나의 결과를 공유한다.
- 네트워크 실패 후 같은 refresh를 무조건 재전송하면, 앞선 요청이 서버에서 성공한
  경우 재사용 탐지에 걸릴 수 있다. 성공 여부가 불명확하면 재로그인을 안내한다.

### 주요 오류

- `401 INVALID_TOKEN`: 입력 누락·형식 오류.
- `401 INVALID_REFRESH_TOKEN`: 미등록, 만료·폐기·사용 완료, 비활성 계정 등.
- `429 RATE_LIMITED`: 요청 제한. 즉시 반복 요청하지 않는다.

401이면 로컬 세션과 저장 refresh를 지우고 로그인 화면으로 이동한다.
네트워크/503만으로 인증 성공을 가정하지 않는다.

## 7. POST /api/auth/logout

현재 access token에 연결된 **하나의 서버 세션**을 폐기한다. 모든 기기 일괄 로그아웃이나
카카오 계정 연결 해제 API가 아니다.

### 요청

```http
Content-Type: application/json
Authorization: Bearer <BACKEND_ACCESS_TOKEN>
```

```json
{}
```

Body의 필수·선택 필드는 없다. 컨트롤러는 Body를 사용하지 않으며, Android는 `{}`를
보내면 된다. 서버 세션 ID나 userId를 지정해 다른 세션을 폐기할 수 없다.

### 성공: 200

```json
{
  "success": true
}
```

해당 세션의 access token과 refresh token은 이후 거부된다.
만료·폐기된 access token이나 인증 헤더가 없는 요청은 401이다.
이미 로그아웃된 토큰을 재사용하는 호출이 항상 200이라고 가정하지 않는다.

Android는 로그아웃 시 메모리 access token·사용자 정보와 저장 refresh token을 즉시
삭제하고 로그인 화면으로 이동한다. 서버 요청은 별도로 시도한다. 네트워크 실패나
만료된 access token 때문에 요청이 실패하면 **서버 세션 폐기 완료를 보장할 수 없다**.
로그아웃 이후 늦게 도착한 refresh/로그인 응답이 로컬 세션을 복원하지 않게 한다.

## 8. GET /api/auth/me

현재 access token과 서버 세션을 확인하고 내부 사용자 ID를 반환한다.

### 요청

```http
Authorization: Bearer <BACKEND_ACCESS_TOKEN>
```

Body·Query 필드 없음. Content-Type 헤더 불필요.

### 성공: 200

```json
{
  "user": {
    "id": "7"
  }
}
```

`user.id`는 필수 string이다. 현재 응답에는 닉네임·이메일·프로필·토큰·`success`가 없다.
이 API는 토큰을 갱신하지 않는다. JWT 서명·만료와 서버 세션·활성 계정을 검증한다.
인증 실패는 401이며, 서버 장애는 일반 500이 될 수 있다.

## 9. HTTP 상태와 오류 code

오류 응답의 기본 구조:

```json
{
  "success": false,
  "code": "INVALID_ACCESS_TOKEN",
  "message": "INVALID_ACCESS_TOKEN"
}
```

AuthError는 `message`도 code와 동일하다. 일반 중복 키 오류의 message는
`Account information is unavailable.`, 일반 500의 message는
`An unexpected server error occurred.`, AUTH_DISABLED의 message는
`Server session authentication is disabled.`이다. 화면 처리는 message 문자열보다
HTTP 상태와 code를 기준으로 한다.

| HTTP | code | 적용/원인 | 프론트엔드 처리 |
| --- | --- | --- | --- |
| 400 | INVALID_NICKNAME | 가입 닉네임 검증 실패 | 입력 화면 유지, 수정 안내 |
| 400 | INVALID_NAME | 선택 name 검증 실패 | 해당 입력 수정 |
| 400 | INVALID_BIRTH_DATE | 선택 birthDate 검증 실패 | 날짜 수정 |
| 400 | INVALID_GENDER | 선택 gender 검증 실패 | 허용 값 사용 |
| 401 | INVALID_SOCIAL_CREDENTIAL | 카카오 입력·검증 실패 | 로그인 유지, 카카오 로그인 재시도 |
| 401 | INVALID_LOGIN | 연결 계정 로그인 불가/내부 ID 부적합 | 홈 진입 차단, 문의 안내 |
| 401 | INVALID_TOKEN | 가입/refresh Body 토큰 형식 오류 | 해당 토큰 사용 중단, 흐름 재시작 |
| 401 | INVALID_SOCIAL_GRANT | 가입 토큰 미등록·만료·사용 완료 | 카카오 로그인부터 다시 시작 |
| 401 | INVALID_REFRESH_TOKEN | refresh 거부/재사용 감지 | 로컬 세션 삭제, 로그인 이동 |
| 401 | AUTHENTICATION_REQUIRED | logout/me의 Bearer 누락·형식 오류 | 헤더 점검, 세션 없으면 로그인 |
| 401 | INVALID_ACCESS_TOKEN | logout/me의 JWT 위조·만료·폐기·계정 비활성 등 | 갱신 또는 재로그인; logout은 로컬 삭제 유지 |
| 409 | NICKNAME_UNAVAILABLE | 가입 닉네임 중복 | 닉네임 수정 후 재시도 |
| 409 | ACCOUNT_CONFLICT | DB 중복 키 충돌 | 가입 성공 가정 금지, 상태 확인/재로그인 |
| 429 | RATE_LIMITED | IP 요청 제한 | 연타 차단, 나중에 재시도 |
| 503 | SOCIAL_NOT_CONFIGURED | 카카오 서버 설정 누락 | 로그인 유지, 서버 담당자 확인 |
| 503 | SOCIAL_PROVIDER_UNAVAILABLE | 카카오 서버/네트워크 오류 | 로그인 유지, 나중에 재시도 |
| 503 | AUTH_DISABLED | jwt 모드가 아닌 환경 | 주소·서버 인증 모드 확인 |
| 500 | INTERNAL_SERVER_ERROR | 예상하지 못한 서버/DB 오류 | 성공 가정 금지, 문의/재시도 안내 |

위 표는 작성 대상 5개 API의 구현에서 확인한 오류이다. `/me`에는 컨트롤러의
IP rate 제한이 적용되지 않는다. 다른 네 API는 IP 기준 공통 120회/900초를 검사하며,
카카오 교환은 추가 30회/900초, 가입 완료는 추가 20회/3600초 제한도 검사한다.
서버 코드는 429에 `retryAfter` JSON 필드를 제공하지 않는다.

이 5개 API에는 사용자 ID 불일치용 403이나 리소스 조회용 404가 별도 구현되어 있지 않다.
기록 API의 `403 FORBIDDEN`·`404 NOT_FOUND`와 혼동하지 않는다. 잘못된 URL은 현재
앱의 공통 `404 NOT_FOUND`가 될 수 있으나, 배포 프록시 등의 응답까지 보장하지 않는다.
정상 JSON을 전제로 한 필드 검증 계약이며, 잘못된 JSON 문법을 위 400 code 중 하나로
변환하는 처리는 없다. 현재 앱 공통 오류 처리에서는 일반 500으로 처리될 수 있다.

## 10. 사용자 ID·기록 API 연동

- 인증 응답의 `user.id`와 `/me`의 `user.id`는 **문자열**이다.
  DB의 양의 unsigned BIGINT를 십진수 문자열로 손실 없이 표현한다.
- 서버 `req.user.id`도 정규화된 문자열이다. 서버 범위는
  `1`~`18446744073709551615`이며 앞의 0, 공백, 지수 표기를 허용하지 않는다.
- JavaScript Number의 안전한 정수 최대값은 `9007199254740991`이다.
  큰 ID를 Number로 변환하면 안 된다. Android signed Long 최대값
  `9223372036854775807`보다 큰 unsigned BIGINT도 Long에 담을 수 없다.
- 현재 Android는 응답 ID를 `toLongOrNull()`로 변환한다. 전체 DB 범위 지원을 위해
  세션·요청 모델에서 ID를 십진수 문자열로 유지하는 후속 수정이 필요하다.
- 보호된 홈·기록·감상 상태 API에는 백엔드 access token을 Bearer로 전달한다.
  기존 body/query `userId`는 가능하면 생략하고 서버 인증 ID를 사용한다.
  전달할 경우 인증 ID와 일치해야 하며 불일치·잘못된 ID는 기존 `403 FORBIDDEN`이다.
- 기존 기록 API의 작은 userId 응답은 호환성을 위해 안전한 숫자로 남을 수 있고,
  큰 userId는 문자열이다. 인증 API의 문자열 ID 계약과 구분한다.
- 타인/미존재 기록 수정·삭제는 기존 정책대로 `404 NOT_FOUND`이다.
  403/404만으로 다른 사용자의 기록을 조회하거나 로그인 계정을 바꾸지 않는다.

## 11. Android 화면 전환·세션 처리

1. 최초 실행은 투어 → 완료/Skip → 로그인 화면 순서로 진행한다.
   투어 완료 여부와 로그인 세션은 분리한다.
2. 카카오 버튼으로 SDK 인증을 수행한다. 취소·실패면 로그인 화면을 유지한다.
3. SDK 토큰으로 `/social/kakao` 호출:
   - 세션 응답: access·refresh·user·expiresIn을 확인하고 저장한 뒤 홈으로 이동.
   - `requiresSignup: true`: 가입 토큰·만료 정보를 유지하며 닉네임 입력 화면으로 이동.
     로그인 완료로 취급하지 않는다.
4. 닉네임 제출 시 `/social/signup` 호출. 201의 완전한 세션 응답을 저장한 경우에만
   홈으로 이동하고 가입 화면이 뒤로 가기로 다시 열리지 않도록 한다.
5. 다음 실행에서는 유효한 메모리 세션 또는 저장 refresh로 서버 갱신 성공을 확인한다.
   refresh 성공 시 새 토큰을 저장하고 홈으로 이동한다. 토큰 존재 여부만으로 인증을
   완료하거나 userId를 하드코딩하지 않는다.
6. 보호 API에서 401이면 refresh를 한 번 직렬화해 처리하거나 로그인으로 돌아간다.
   갱신 실패를 무한 반복하지 않는다. 네트워크 장애 시 새 인증 성공을 가장하지 않는다.
7. 로그아웃은 로컬 세션을 먼저 삭제하고 로그인 화면으로 이동한다. 뒤로 가기로 홈에
   복귀하거나 오래된 비동기 응답으로 세션이 되살아나지 않도록 한다.

위 화면 전환은 프론트엔드 연동 요구사항이다. 현재 Android는 로그인·refresh·logout
호출과 세션 관리는 연결되어 있지만, `requiresSignup`을 `SIGNUP_REQUIRED`로 처리하며
`socialSignupToken`·`requiredFields` 응답 필드와 `/social/signup` 호출 모델이 없다.
닉네임 입력과 가입 완료 연결은 아직 구현해야 한다. `/me` Retrofit 선언도 현재 없다.
기존 Android 로컬 회원가입/선호 설정 완료만으로 서버 세션이 생성되지는 않는다.

토큰과 Authorization 헤더를 Logcat, 분석 이벤트, 오류 리포트에 넣지 않는다.
현재 Android 방식처럼 refresh는 암호화 저장하고 access는 메모리에서 관리한다.

## 12. 검증 범위 및 구현 근거

현재 소스와 기존 Mock 통합 테스트를 기준으로 작성했다. 이번 문서 작업에서는
실제 API 호출, DB 접근, 카카오 호출, AWS 접근, 마이그레이션·배포를 수행하지 않았다.
실제 서버 URL, 인증 모드/환경변수 설정, 실제 DB 스키마·적용 이력, 카카오 앱 ID와
Android 서명/콜백 설정, 실제 신규 가입·기존 회원 로그인은 별도 검증이 필요하다.

구현 근거:

- [라우트와 me 응답](../routes/authRoutes.js)
- [상태 코드·rate 제한·오류 변환](../controllers/authController.js)
- [소셜 분기·가입·세션·refresh·logout](../services/authService.js)
- [닉네임·선택 프로필·토큰 검증](../services/authValidation.js)
- [카카오 검증과 공급자 오류](../services/social/providerVerifier.js)
- [Bearer 인증](../middleware/authenticate.js), [인증 모드](../middleware/authentication.js)
- [수명 기본값](../config/auth.js), [사용자 ID 정규화](../utils/userId.js)
- [가입 저장·트랜잭션](../repositories/authRepository.js)
- [앱 연결·공통 오류](../app.js), [오류 JSON 구조](../utils/errorResponse.js)
- [앱 Mock 통합 테스트](../test/authIntegration.test.js)

이 명세는 현재 구현과 맞췄다. 기존 Swagger의 SocialAccess/SocialSignup 등 스키마에는
`additionalProperties: false`가 있으나 실제 검증기는 알 수 없는 필드를 일괄 거부하지
않는다. 추가 필드 허용·저장을 약속하지 않고 본 명세의 필드만 전송한다.
Android의 기존 `docs/ANDROID_KAKAO_AUTH.md`에는 백엔드 인증 경로가 없다는 이전
설명이 남아 있다. 현재 QA 소스에는 경로가 연결되어 있으나 실제 배포·가용성 확인은
완료되지 않았다는 것이 현재 상태이다. 이번 작업에서 이들 문서·구현은 수정하지 않았다.

## 13. 프론트엔드 확인 요청 사항

- [ ] **기존 회원가입 화면 재사용 가능 여부**: UI 재사용과 서버 소셜 가입 처리를
  구분하고, 필수 이메일·전화번호·비밀번호 없이 닉네임만 제출할 수 있는지 확인.
- [ ] **카카오 신규 사용자 닉네임 입력 화면**: 신규 화면/기존 화면 선택,
  1~100 길이·공백 처리·중복 오류 표시·취소 동작 확인.
- [ ] **requiresSignup 처리 방식**: 두 종류의 200 응답 분기, 가입 토큰/만료 정보 보관,
  토큰 만료 시 카카오 재인증, 중복 제출 방지 확인.
- [ ] **회원가입 성공 후 홈 이동**: `/social/signup` 모델·호출 추가,
  201 세션 저장 완료 후에만 홈 이동, 뒤로 가기 우회 방지 확인.
- [ ] **자동 로그인·로그아웃**: refresh 직렬화와 원자적 토큰 교체,
  로컬 즉시 삭제, 늦은 응답 무시, 서버 로그아웃 실패 시 처리 확인.
- [ ] **인증 오류 화면 처리**: 400 입력 오류, 401 재로그인, 409 중복,
  429 대기, 503 준비/장애, 네트워크 오류를 구분하고 토큰 없는 홈 진입 차단 확인.
- [ ] **주소·ID 계약**: 승인된 HTTPS Base URL 확정 후 재빌드,
  unsigned BIGINT를 보존하는 문자열 ID 모델 적용 범위 확인.
