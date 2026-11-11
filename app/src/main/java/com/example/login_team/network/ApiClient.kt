package com.example.login_team.network

import com.example.login_team.BuildConfig
import com.example.login_team.common.AuthRepository
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {

    // local.properties의 litcut.apiBaseUrl (없으면 기존 개발 서버 주소). app/build.gradle.kts 참고.
    private val DEFAULT_BASE_URL = BuildConfig.API_BASE_URL

    @Volatile
    private var baseUrl: String = DEFAULT_BASE_URL

    // BODY 레벨은 토큰·개인정보가 담긴 요청/응답 본문을 Logcat에 남기므로 쓰지 않는다.
    // 디버그 빌드에서도 메서드·URL·상태코드만 남기고, 릴리스 빌드는 아무것도 남기지 않는다.
    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
        redactHeader("Authorization")
        redactHeader("Cookie")
        redactHeader("Set-Cookie")
    }

    // refresh 전용 클라이언트. Authenticator 안에서 동기 대기하며 호출되므로
    // 메인 클라이언트의 Dispatcher와 분리해 교착을 피한다.
    private val authOkHttpClient = OkHttpClient.Builder()
        .addInterceptor(loggingInterceptor)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val okHttpClient = authOkHttpClient.newBuilder()
        .addInterceptor(AuthInterceptor())
        .authenticator(TokenAuthenticator { refreshAccessToken() })
        .build()

    // 챗봇 응답은 10~20초 걸릴 수 있어(CHAT_API_SPEC.md) 이 호출만 읽기 타임아웃을 60초로 늘린다.
    private val chatOkHttpClient = okHttpClient.newBuilder()
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    @Volatile
    var service: ApiService = buildService(okHttpClient)
        private set

    // Bearer 자동 부착·401 재시도가 없는 인증 전용 서비스 (토큰 갱신 호출용).
    @Volatile
    var authService: ApiService = buildService(authOkHttpClient)
        private set

    @Volatile
    var chatService: ApiService = buildService(chatOkHttpClient)
        private set

    private fun buildService(client: OkHttpClient): ApiService {
        val retrofit = Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
        return retrofit.create(ApiService::class.java)
    }

    private fun refreshAccessToken(): String? = runBlocking {
        when (val result = AuthRepository.refreshSession()) {
            is AuthRepository.AuthResult.Success -> result.data.accessToken
            else -> null
        }
    }

    // 테스트에서 MockWebServer 주소로 바꿔치기할 때만 사용한다. 운영 코드 경로는 그대로 DEFAULT_BASE_URL을 쓴다.
    fun setBaseUrlForTesting(url: String) {
        baseUrl = url
        service = buildService(okHttpClient)
        authService = buildService(authOkHttpClient)
        chatService = buildService(chatOkHttpClient)
    }

    fun resetBaseUrlForTesting() {
        setBaseUrlForTesting(DEFAULT_BASE_URL)
    }
}
