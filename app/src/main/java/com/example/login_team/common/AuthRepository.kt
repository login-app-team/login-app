package com.example.login_team.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Log
import androidx.exifinterface.media.ExifInterface
import com.example.login_team.network.ApiClient
import com.example.login_team.network.AuthErrorBody
import com.example.login_team.network.AuthSessionBody
import com.example.login_team.network.EmailCodeVerifyRequest
import com.example.login_team.network.EmailLoginRequest
import com.example.login_team.network.EmailPasswordResetRequest
import com.example.login_team.network.EmailRequest
import com.example.login_team.network.EmailSignupRequest
import com.example.login_team.network.GoogleLoginRequest
import com.example.login_team.network.KakaoLoginRequest
import com.example.login_team.network.MeUserDto
import com.example.login_team.network.NaverLoginRequest
import com.example.login_team.network.ProfileUpdateRequest
import com.example.login_team.network.SocialSignupRequest
import com.example.login_team.network.TokenRefreshRequest
import com.google.gson.Gson
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response
import java.io.ByteArrayOutputStream

// 카카오·구글·네이버·이메일 로그인/회원가입 서버 연동
// (KAKAO_LOGIN_SIGNUP_API_SPEC.md, FRONT_GOOGLE_LOGIN.md, FRONT_NAVER_LOGIN.md, FRONT_EMAIL_LOGIN.md 기준).
// 서버가 아직 QA 배포 전이라 실제 호출 검증은 MockWebServer 테스트(AuthApiMockTest)로 한다.
object AuthRepository {

    private const val TAG = "AuthRepository"
    private val gson = Gson()

    // 여러 보호 API가 동시에 401을 받아도 refresh는 한 번만 실행하고 결과를 공유한다 (명세 6번).
    private val refreshMutex = Mutex()
    private var inFlightRefresh: CompletableDeferred<AuthResult<AuthSession>>? = null

    data class AuthSession(
        val accessToken: String,
        val refreshToken: String,
        val tokenType: String,
        val expiresIn: Int,
        val userId: String,
        val nickname: String
    )

    data class SignupRequired(
        val socialSignupToken: String,
        val expiresIn: Int,
        val requiredFields: List<String>
    )

    sealed class SocialLoginOutcome {
        data class LoggedIn(val session: AuthSession) : SocialLoginOutcome()
        data class NeedsSignup(val info: SignupRequired) : SocialLoginOutcome()
    }

    sealed class AuthResult<out T> {
        data class Success<out T>(val data: T) : AuthResult<T>()
        data class ApiError(
            val httpCode: Int,
            val code: String?,
            val message: String?,
            // 409 EMAIL_ALREADY_REGISTERED에만 붙는다 (카카오/네이버/구글/이메일 표시용).
            val existingLoginMethods: List<String> = emptyList(),
            // 429 LOGIN_LOCKED에만 붙는다.
            val retryAfterSeconds: Int? = null
        ) : AuthResult<Nothing>()
        data class NetworkError(val throwable: Throwable) : AuthResult<Nothing>()
    }

    // ─── 카카오 로그인 ───
    suspend fun kakaoLogin(kakaoAccessToken: String): AuthResult<SocialLoginOutcome> =
        socialLogin { ApiClient.service.kakaoLogin(KakaoLoginRequest(kakaoAccessToken)) }

    // ─── 구글 로그인 (FRONT_GOOGLE_LOGIN.md) ───
    suspend fun googleLogin(idToken: String): AuthResult<SocialLoginOutcome> =
        socialLogin { ApiClient.service.googleLogin(GoogleLoginRequest(idToken)) }

    // ─── 네이버 로그인 (FRONT_NAVER_LOGIN.md) ───
    suspend fun naverLogin(accessToken: String): AuthResult<SocialLoginOutcome> =
        socialLogin { ApiClient.service.naverLogin(NaverLoginRequest(accessToken)) }

    // 카카오/구글/네이버 모두 같은 응답 모양(세션 또는 requiresSignup)이라 호출만 바꿔 공유한다.
    private suspend fun socialLogin(call: suspend () -> Response<AuthSessionBody>): AuthResult<SocialLoginOutcome> {
        return try {
            val response = call()
            val body = response.body()
            when {
                !response.isSuccessful -> apiError(response)

                body?.requiresSignup == true && !body.socialSignupToken.isNullOrBlank() -> {
                    AuthResult.Success(
                        SocialLoginOutcome.NeedsSignup(
                            SignupRequired(
                                socialSignupToken = body.socialSignupToken,
                                expiresIn = body.expiresIn ?: 600,
                                requiredFields = body.requiredFields.orEmpty()
                            )
                        )
                    )
                }

                body?.toSessionOrNull() != null -> {
                    val session = body.toSessionOrNull()!!
                    storeSession(session)
                    AuthResult.Success(SocialLoginOutcome.LoggedIn(session))
                }

                else -> AuthResult.ApiError(response.code(), null, "서버 응답 형식이 올바르지 않습니다")
            }
        } catch (e: Exception) {
            Log.e(TAG, "socialLogin error: ${e.message}", e)
            AuthResult.NetworkError(e)
        }
    }

    // ─── 이메일 가입: 인증번호 발송/확인 (FRONT_EMAIL_LOGIN.md) ───

    data class EmailCodeSent(val expiresIn: Int, val resendAfter: Int)
    data class EmailVerified(val verificationToken: String, val expiresIn: Int)

    suspend fun emailSignupSendCode(email: String): AuthResult<EmailCodeSent> = try {
        val response = ApiClient.service.emailSignupSendCode(EmailRequest(email))
        val body = response.body()
        if (!response.isSuccessful) apiError(response)
        else AuthResult.Success(EmailCodeSent(body?.expiresIn ?: 600, body?.resendAfter ?: 60))
    } catch (e: Exception) {
        Log.e(TAG, "emailSignupSendCode error: ${e.message}", e)
        AuthResult.NetworkError(e)
    }

    suspend fun emailSignupVerifyCode(email: String, code: String): AuthResult<EmailVerified> = try {
        val response = ApiClient.service.emailSignupVerifyCode(EmailCodeVerifyRequest(email, code))
        val token = response.body()?.verificationToken
        when {
            !response.isSuccessful -> apiError(response)
            token.isNullOrBlank() -> AuthResult.ApiError(response.code(), null, "서버 응답 형식이 올바르지 않습니다")
            else -> AuthResult.Success(EmailVerified(token, response.body()?.expiresIn ?: 600))
        }
    } catch (e: Exception) {
        Log.e(TAG, "emailSignupVerifyCode error: ${e.message}", e)
        AuthResult.NetworkError(e)
    }

    suspend fun emailSignup(
        verificationToken: String,
        password: String,
        passwordConfirm: String,
        nickname: String,
        name: String? = null,
        birthDate: String? = null,
        gender: String? = null
    ): AuthResult<AuthSession> = try {
        val response = ApiClient.service.emailSignup(
            EmailSignupRequest(verificationToken, password, passwordConfirm, nickname, name, birthDate, gender)
        )
        val session = response.body()?.toSessionOrNull()
        when {
            !response.isSuccessful -> apiError(response)
            session == null -> AuthResult.ApiError(response.code(), null, "서버 응답 형식이 올바르지 않습니다")
            else -> {
                storeSession(session)
                AuthResult.Success(session)
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "emailSignup error: ${e.message}", e)
        AuthResult.NetworkError(e)
    }

    // ─── 이메일 로그인 ───
    suspend fun emailLogin(email: String, password: String): AuthResult<AuthSession> = try {
        val response = ApiClient.service.emailLogin(EmailLoginRequest(email, password))
        val session = response.body()?.toSessionOrNull()
        when {
            !response.isSuccessful -> apiError(response)
            session == null -> AuthResult.ApiError(response.code(), null, "서버 응답 형식이 올바르지 않습니다")
            else -> {
                storeSession(session)
                AuthResult.Success(session)
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "emailLogin error: ${e.message}", e)
        AuthResult.NetworkError(e)
    }

    // ─── 이메일 비밀번호 재설정 ───
    suspend fun emailPasswordSendCode(email: String): AuthResult<EmailCodeSent> = try {
        val response = ApiClient.service.emailPasswordSendCode(EmailRequest(email))
        val body = response.body()
        if (!response.isSuccessful) apiError(response)
        else AuthResult.Success(EmailCodeSent(body?.expiresIn ?: 600, body?.resendAfter ?: 60))
    } catch (e: Exception) {
        Log.e(TAG, "emailPasswordSendCode error: ${e.message}", e)
        AuthResult.NetworkError(e)
    }

    suspend fun emailPasswordVerifyCode(email: String, code: String): AuthResult<EmailVerified> = try {
        val response = ApiClient.service.emailPasswordVerifyCode(EmailCodeVerifyRequest(email, code))
        val token = response.body()?.verificationToken
        when {
            !response.isSuccessful -> apiError(response)
            token.isNullOrBlank() -> AuthResult.ApiError(response.code(), null, "서버 응답 형식이 올바르지 않습니다")
            else -> AuthResult.Success(EmailVerified(token, response.body()?.expiresIn ?: 600))
        }
    } catch (e: Exception) {
        Log.e(TAG, "emailPasswordVerifyCode error: ${e.message}", e)
        AuthResult.NetworkError(e)
    }

    suspend fun emailPasswordReset(
        verificationToken: String,
        password: String,
        passwordConfirm: String
    ): AuthResult<Unit> = try {
        val response = ApiClient.service.emailPasswordReset(
            EmailPasswordResetRequest(verificationToken, password, passwordConfirm)
        )
        if (response.isSuccessful) AuthResult.Success(Unit) else apiError(response)
    } catch (e: Exception) {
        Log.e(TAG, "emailPasswordReset error: ${e.message}", e)
        AuthResult.NetworkError(e)
    }

    // ─── 회원가입 완료 ───
    suspend fun socialSignup(
        socialSignupToken: String,
        nickname: String,
        name: String? = null,
        birthDate: String? = null,
        gender: String? = null
    ): AuthResult<AuthSession> {
        return try {
            val response = ApiClient.service.socialSignup(
                SocialSignupRequest(socialSignupToken, nickname, name, birthDate, gender)
            )
            val session = response.body()?.toSessionOrNull()
            when {
                !response.isSuccessful -> apiError(response)
                session == null -> AuthResult.ApiError(response.code(), null, "서버 응답 형식이 올바르지 않습니다")
                else -> {
                    storeSession(session)
                    AuthResult.Success(session)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "socialSignup error: ${e.message}", e)
            AuthResult.NetworkError(e)
        }
    }

    // ─── 세션 갱신 ───
    suspend fun refreshSession(): AuthResult<AuthSession> {
        // 확인과 등록을 한 잠금 안에서 해야 두 요청이 같은 refresh token을 동시에 보내지 않는다.
        // (서버는 이미 사용된 refresh token이 다시 오면 세션 전체를 폐기한다.)
        val deferred = CompletableDeferred<AuthResult<AuthSession>>()
        val waiting = refreshMutex.withLock {
            inFlightRefresh ?: run { inFlightRefresh = deferred; null }
        }
        if (waiting != null) return waiting.await()

        val result: AuthResult<AuthSession> = try {
            val refreshToken = AuthTokenStore.getRefreshToken()
            if (refreshToken == null) {
                AuthResult.ApiError(401, "INVALID_REFRESH_TOKEN", "저장된 refresh token이 없습니다")
            } else {
                // 401 Authenticator 안에서도 호출되므로 Bearer 부착·재시도가 없는 authService를 쓴다.
                val response = ApiClient.authService.refreshToken(TokenRefreshRequest(refreshToken))
                if (!response.isSuccessful) {
                    val error = apiError(response)
                    // refresh가 401이면 에러 코드(INVALID_REFRESH_TOKEN, 형식 오류 INVALID_TOKEN 등)와 상관없이
                    // 이 refresh token으로는 복구할 수 없으므로 만료로 본다.
                    // 5xx·401 외 4xx는 일시 오류일 수 있어 세션을 유지한다.
                    if (response.code() == 401) {
                        clearSession()
                        SessionExpiryNotifier.notifyExpired()
                    }
                    error
                } else {
                    val session = response.body()?.toSessionOrNull()
                    if (session == null) {
                        AuthResult.ApiError(response.code(), null, "서버 응답 형식이 올바르지 않습니다")
                    } else {
                        storeSession(session)
                        AuthResult.Success(session)
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "refreshSession error: ${e.message}", e)
            AuthResult.NetworkError(e)
        } finally {
            refreshMutex.withLock { inFlightRefresh = null }
        }

        deferred.complete(result)
        return result
    }

    // ─── 로그아웃 ───
    // 명세 7번: 로컬 세션을 먼저 지우고, 서버 세션 폐기 요청은 별도로(실패해도 로컬 상태에 영향 없이) 시도한다.
    suspend fun logout(): AuthResult<Unit> {
        val accessToken = AuthTokenStore.getAccessToken()
        SessionExpiryNotifier.suppressUntilNextSession()
        clearSession()
        if (accessToken == null) return AuthResult.Success(Unit)
        return try {
            val response = ApiClient.service.logout("Bearer $accessToken", emptyMap())
            if (response.isSuccessful) AuthResult.Success(Unit) else apiError(response)
        } catch (e: Exception) {
            Log.e(TAG, "logout error: ${e.message}", e)
            AuthResult.NetworkError(e)
        }
    }

    // ─── 내 정보 ───
    // Authorization은 AuthInterceptor가 자동으로 붙인다. 메모리 access token이 없어도(예: 앱
    // 재시작 직후) 호출해서, 401이면 TokenAuthenticator가 저장된 refresh token으로 복구를 시도한다.
    suspend fun getMe(): AuthResult<MeUserDto> {
        return try {
            val response = ApiClient.service.getMe()
            val user = response.body()?.user
            when {
                !response.isSuccessful -> apiError(response)
                user == null -> AuthResult.ApiError(response.code(), null, "서버 응답 형식이 올바르지 않습니다")
                else -> {
                    AuthTokenStore.updateProfile(user.nickname, user.gender, user.birthDate, user.email, user.profileImageUrl)
                    AuthResult.Success(user)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "getMe error: ${e.message}", e)
            AuthResult.NetworkError(e)
        }
    }

    // ─── 내 정보 수정 ───
    suspend fun updateMe(
        nickname: String? = null,
        name: String? = null,
        birthDate: String? = null,
        gender: String? = null
    ): AuthResult<MeUserDto> {
        return try {
            val response = ApiClient.service.updateMe(
                ProfileUpdateRequest(nickname = nickname, name = name, birthDate = birthDate, gender = gender)
            )
            val user = response.body()?.user
            when {
                !response.isSuccessful -> apiError(response)
                user == null -> AuthResult.ApiError(response.code(), null, "서버 응답 형식이 올바르지 않습니다")
                else -> {
                    // 홈/추천 인사말, 마이페이지 등 다른 화면이 서버 재조회 없이도 바로 최신 값을
                    // 보여줄 수 있도록 프로필 전체를 캐시에 반영한다.
                    AuthTokenStore.updateProfile(user.nickname, user.gender, user.birthDate, user.email, user.profileImageUrl)
                    AuthResult.Success(user)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "updateMe error: ${e.message}", e)
            AuthResult.NetworkError(e)
        }
    }

    // ─── 프로필 사진 업로드 (FRONT_PROFILE_IMAGE_UPLOAD.md) ───
    // 기기 사진을 긴 변 1024px, JPEG 품질 85로 변환해 올린다. 변환은 로컬 문제이므로 실패하면
    // 서버 코드와 같은 "INVALID_IMAGE"로 맞춰서 호출부가 메시지 매핑을 하나로 쓸 수 있게 한다.
    suspend fun uploadProfileImage(context: Context, uri: Uri): AuthResult<MeUserDto> {
        val jpegBytes = try {
            prepareProfileImageJpeg(context, uri)
        } catch (e: Exception) {
            Log.e(TAG, "prepareProfileImageJpeg error: ${e.message}", e)
            return AuthResult.ApiError(400, "INVALID_IMAGE", "이미지를 읽을 수 없습니다")
        }
        return try {
            val body = jpegBytes.toRequestBody("image/jpeg".toMediaTypeOrNull())
            val part = MultipartBody.Part.createFormData("image", "profile.jpg", body)
            val response = ApiClient.service.uploadProfileImage(part)
            val user = response.body()?.user
            when {
                !response.isSuccessful -> apiError(response)
                user == null -> AuthResult.ApiError(response.code(), null, "서버 응답 형식이 올바르지 않습니다")
                else -> {
                    AuthTokenStore.updateProfile(user.nickname, user.gender, user.birthDate, user.email, user.profileImageUrl)
                    AuthResult.Success(user)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "uploadProfileImage error: ${e.message}", e)
            AuthResult.NetworkError(e)
        }
    }

    suspend fun deleteProfileImage(): AuthResult<MeUserDto> {
        return try {
            val response = ApiClient.service.deleteProfileImage()
            val user = response.body()?.user
            when {
                !response.isSuccessful -> apiError(response)
                user == null -> AuthResult.ApiError(response.code(), null, "서버 응답 형식이 올바르지 않습니다")
                else -> {
                    AuthTokenStore.updateProfile(user.nickname, user.gender, user.birthDate, user.email, user.profileImageUrl)
                    AuthResult.Success(user)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "deleteProfileImage error: ${e.message}", e)
            AuthResult.NetworkError(e)
        }
    }

    private const val PROFILE_IMAGE_MAX_DIMENSION = 1024
    private const val PROFILE_IMAGE_JPEG_QUALITY = 85

    // EXIF 회전을 먼저 적용한 뒤 JPEG로 다시 인코딩한다 — 디코딩만 하면 방향 정보가 사라진다.
    private suspend fun prepareProfileImageJpeg(context: Context, uri: Uri): ByteArray =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val orientation = resolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL

            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOptions) }

            var sampleSize = 1
            while (boundsOptions.outWidth / (sampleSize * 2) >= PROFILE_IMAGE_MAX_DIMENSION &&
                boundsOptions.outHeight / (sampleSize * 2) >= PROFILE_IMAGE_MAX_DIMENSION
            ) {
                sampleSize *= 2
            }

            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, BitmapFactory.Options().apply { inSampleSize = sampleSize })
            } ?: throw IllegalStateException("이미지를 디코딩할 수 없습니다: $uri")

            val finalBitmap = decoded.rotateAndScale(orientation, PROFILE_IMAGE_MAX_DIMENSION)
            val output = ByteArrayOutputStream()
            finalBitmap.compress(Bitmap.CompressFormat.JPEG, PROFILE_IMAGE_JPEG_QUALITY, output)
            finalBitmap.recycle()
            output.toByteArray()
        }

    private fun Bitmap.rotateAndScale(orientation: Int, maxDimension: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
        }
        val longSide = maxOf(width, height)
        if (longSide > maxDimension) {
            val scale = maxDimension.toFloat() / longSide
            matrix.postScale(scale, scale)
        }
        val rotated = Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
        if (rotated !== this) recycle()
        return rotated
    }

    // ─── 회원 탈퇴 ───
    // 명세: 재인증 없이 바로 처리되므로 호출 전 화면에서 확인을 받아야 한다. 성공하면 서버의
    // 모든 토큰이 즉시 무효화되므로, 로그아웃과 동일하게 로컬 세션도 바로 지운다.
    suspend fun deleteAccount(): AuthResult<Unit> {
        return try {
            val response = ApiClient.service.deleteMe()
            if (response.isSuccessful) {
                clearSession()
                AuthResult.Success(Unit)
            } else {
                apiError(response)
            }
        } catch (e: Exception) {
            Log.e(TAG, "deleteAccount error: ${e.message}", e)
            AuthResult.NetworkError(e)
        }
    }

    fun clearSession() {
        AuthTokenStore.clear()
    }

    // 409 EMAIL_ALREADY_REGISTERED 안내 문구 (FRONT_GOOGLE_LOGIN.md 4-3 등 모든 로그인 방식 공통).
    fun existingLoginMethodsMessage(methods: List<String>): String {
        val labels = methods.mapNotNull {
            when (it) {
                "KAKAO" -> "카카오"
                "NAVER" -> "네이버"
                "GOOGLE" -> "구글"
                "EMAIL" -> "이메일"
                "PHONE" -> "휴대폰 번호"
                else -> null
            }
        }
        val joined = labels.joinToString(", ").ifEmpty { "다른 방법" }
        return "이미 ${joined}로 가입된 이메일이에요. ${joined}로 로그인해 주세요."
    }

    private fun storeSession(session: AuthSession) {
        AuthTokenStore.save(session.accessToken, session.refreshToken, session.userId, session.nickname)
        SessionExpiryNotifier.reset()
    }

    private fun AuthSessionBody?.toSessionOrNull(): AuthSession? {
        if (this == null) return null
        if (accessToken.isNullOrBlank() || refreshToken.isNullOrBlank() || user == null) return null
        return AuthSession(
            accessToken = accessToken,
            refreshToken = refreshToken,
            tokenType = tokenType ?: "Bearer",
            expiresIn = expiresIn ?: 900,
            userId = user.id,
            nickname = user.nickname ?: ""
        )
    }

    private fun apiError(response: Response<*>): AuthResult.ApiError {
        val raw = response.errorBody()?.string()
        val parsed = raw?.let { runCatching { gson.fromJson(it, AuthErrorBody::class.java) }.getOrNull() }
        return AuthResult.ApiError(
            response.code(),
            parsed?.code,
            parsed?.message,
            parsed?.existingLoginMethods.orEmpty(),
            parsed?.retryAfterSeconds
        )
    }
}
