package com.example.login_team.common

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys

// 서버 세션 토큰 보관소 (KAKAO_LOGIN_SIGNUP_API_SPEC.md 11번: refresh token은 암호화 저장,
// access token은 메모리에서만 관리 — Logcat/분석 이벤트에 남기지 않는다).
// refreshToken은 프로세스 생존 중에는 메모리 캐시도 같이 쓴다. 디스크 접근을 줄이고,
// init(context)을 호출하지 않은 상태(예: 순수 JVM 단위 테스트)에서도 동작하게 하기 위함이다.
object AuthTokenStore {

    private const val PREF_NAME = "auth_secure_prefs"
    private const val KEY_REFRESH_TOKEN = "refresh_token"

    @Volatile private var accessToken: String? = null
    @Volatile private var userId: String? = null
    @Volatile private var nickname: String? = null
    @Volatile private var gender: String? = null
    @Volatile private var birthDate: String? = null
    @Volatile private var email: String? = null
    @Volatile private var refreshTokenCache: String? = null
    // 사용자가 설정에서 고른 프로필 사진의 기기 로컬 URI. 명장면 사진과 같은 이유로 서버에는
    // 올리지 않고(RecordRepository.saveHighlight 참고) 화면 간 공유 캐시로만 쓴다.
    @Volatile private var avatarUri: String? = null
    // 카카오·네이버 로그인 시 서버가 저장해 둔 소셜 프로필 사진 URL(https, GET/PATCH /api/auth/me
    // 응답의 profileImageUrl). 갤러리 업로드 API가 아직 없어 avatarUri와 달리 앱에서 바꿀 수는 없다.
    @Volatile private var profileImageUrl: String? = null

    @Volatile private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        if (prefs != null) return
        val masterKeyAlias = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
        prefs = EncryptedSharedPreferences.create(
            PREF_NAME,
            masterKeyAlias,
            context.applicationContext,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
        refreshTokenCache = prefs?.getString(KEY_REFRESH_TOKEN, null)
    }

    fun save(accessToken: String, refreshToken: String, userId: String, nickname: String) {
        this.accessToken = accessToken
        this.userId = userId
        this.nickname = nickname
        refreshTokenCache = refreshToken
        prefs?.edit()?.putString(KEY_REFRESH_TOKEN, refreshToken)?.apply()
    }

    fun getAccessToken(): String? = accessToken

    fun getRefreshToken(): String? = refreshTokenCache

    fun getUserId(): String? = userId

    fun getNickname(): String? = nickname
    fun getGender(): String? = gender
    fun getBirthDate(): String? = birthDate
    fun getEmail(): String? = email
    fun getAvatarUri(): String? = avatarUri
    fun setAvatarUri(uri: String?) { avatarUri = uri }
    fun getProfileImageUrl(): String? = profileImageUrl

    // 아바타로 보여줄 사진 하나를 고른다 — 사용자가 설정에서 직접 고른 사진(avatarUri)이 있으면
    // 그게 우선이고, 없으면 소셜 로그인으로 받아온 서버 사진(profileImageUrl)을 쓴다.
    fun getDisplayAvatarUrl(): String? = avatarUri ?: profileImageUrl

    // GET/PATCH /api/auth/me 응답을 받을 때마다 호출해 화면 간 공유 캐시를 최신 상태로 둔다.
    // 토큰은 그대로 두고 프로필 필드만 갱신한다(서버 응답이 항상 전체 스냅샷이므로 null도 그대로 덮어쓴다).
    // 예: 내 정보 수정 화면에서 저장 직후 마이페이지로 돌아오면, 마이페이지가 서버 재조회를
    // 끝내기 전에도 이 캐시 덕분에 방금 수정한 값을 바로 보여준다(이전엔 닉네임만 이렇게 캐시됐음).
    fun updateProfile(nickname: String?, gender: String?, birthDate: String?, email: String?, profileImageUrl: String?) {
        this.nickname = nickname
        this.gender = gender
        this.birthDate = birthDate
        this.email = email
        this.profileImageUrl = profileImageUrl
    }

    fun hasSession(): Boolean = !getRefreshToken().isNullOrBlank()

    fun clear() {
        accessToken = null
        userId = null
        nickname = null
        gender = null
        birthDate = null
        email = null
        avatarUri = null
        profileImageUrl = null
        refreshTokenCache = null
        prefs?.edit()?.remove(KEY_REFRESH_TOKEN)?.apply()
    }
}
