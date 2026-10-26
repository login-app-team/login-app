package com.example.login_team.network

// ─── 카카오 로그인/회원가입 (KAKAO_LOGIN_SIGNUP_API_SPEC.md 기준) ───

data class KakaoLoginRequest(
    val accessToken: String
)

data class SocialSignupRequest(
    val socialSignupToken: String,
    val nickname: String,
    val name: String? = null,
    val birthDate: String? = null,
    val gender: String? = null
)

// ─── 구글/네이버 로그인 (FRONT_GOOGLE_LOGIN.md, FRONT_NAVER_LOGIN.md) ───
// /social/google, /social/naver 응답도 AuthSessionBody와 같은 모양(세션 또는 requiresSignup)이다.

data class GoogleLoginRequest(
    val idToken: String
)

data class NaverLoginRequest(
    val accessToken: String
)

// ─── 이메일 로그인/가입/재설정 (FRONT_EMAIL_LOGIN.md) ───

data class EmailRequest(
    val email: String
)

data class EmailCodeSentBody(
    val accepted: Boolean = false,
    val expiresIn: Int? = null,
    val resendAfter: Int? = null
)

data class EmailCodeVerifyRequest(
    val email: String,
    val code: String
)

data class EmailVerificationTokenBody(
    val verificationToken: String? = null,
    val expiresIn: Int? = null
)

data class EmailSignupRequest(
    val verificationToken: String,
    val password: String,
    val passwordConfirm: String,
    val nickname: String,
    val name: String? = null,
    val birthDate: String? = null,
    val gender: String? = null
)

data class EmailLoginRequest(
    val email: String,
    val password: String
)

data class EmailPasswordResetRequest(
    val verificationToken: String,
    val password: String,
    val passwordConfirm: String
)

data class TokenRefreshRequest(
    val refreshToken: String
)

data class AuthUserDto(
    val id: String,
    val nickname: String? = null
)

// /social/kakao, /social/signup, /token/refresh가 공통으로 쓰는 응답 모양.
// 세션 발급(로그인/가입 완료)과 requiresSignup(신규 카카오 사용자) 두 경우를
// 하나의 DTO로 받고, AuthRepository에서 SocialLoginOutcome으로 구분한다.
data class AuthSessionBody(
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val tokenType: String? = null,
    val expiresIn: Int? = null,
    val user: AuthUserDto? = null,
    val requiresSignup: Boolean? = null,
    val socialSignupToken: String? = null,
    val requiredFields: List<String>? = null
)

data class LogoutResponse(
    val success: Boolean = false
)

data class MeUserDto(
    val id: String,
    val nickname: String? = null,
    val email: String? = null,
    val name: String? = null,
    val birthDate: String? = null,
    val gender: String? = null,
    val profileImageUrl: String? = null
)

data class MeResponse(
    val user: MeUserDto
)

// PATCH /api/auth/me 요청. 서버는 "생략한 필드 = 유지, null = 지움"으로 해석하지만,
// Gson 기본 직렬화는 null 필드를 보내지 않으므로 여기서는 값이 있는 필드만 채워서 보낸다
// (지금 화면에서 필드를 비워 지우는 기능은 없음).
data class ProfileUpdateRequest(
    val nickname: String? = null,
    val name: String? = null,
    val birthDate: String? = null,
    val gender: String? = null,
    val profileImageUrl: String? = null
)

data class SuccessResponse(
    val success: Boolean = false
)

// 오류 응답 공통 구조 (명세 9번: { success, code, message }).
// existingLoginMethods는 409 EMAIL_ALREADY_REGISTERED, retryAfterSeconds는 429 LOGIN_LOCKED에만 붙는다.
data class AuthErrorBody(
    val success: Boolean = false,
    val code: String? = null,
    val message: String? = null,
    val existingLoginMethods: List<String>? = null,
    val retryAfterSeconds: Int? = null
)
