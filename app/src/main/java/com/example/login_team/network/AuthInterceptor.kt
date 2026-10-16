package com.example.login_team.network

import com.example.login_team.common.AuthTokenStore
import com.example.login_team.common.SessionExpiryNotifier
import okhttp3.Authenticator
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route

private const val AUTHORIZATION = "Authorization"
private const val BEARER_PREFIX = "Bearer "

// 백엔드 Bearer 없이 호출하는 공개 인증 API만 자동 부착·자동 갱신 대상에서 뺀다.
// (카카오 교환·가입·refresh는 바디에 별도 토큰을 담아 호출한다.) logout·me는 보호 API이므로
// 여기 포함되지 않고, 다른 보호 API와 동일하게 Bearer 자동 부착과 401 refresh 재시도를 받는다.
private val PUBLIC_AUTH_PATH_SUFFIXES = listOf(
    "auth/social/kakao",
    "auth/social/signup",
    "auth/token/refresh"
)

internal fun HttpUrl.isAuthEndpoint(): Boolean {
    val path = encodedPath.trimStart('/')
    return PUBLIC_AUTH_PATH_SUFFIXES.any { path.endsWith(it) }
}

// 보호 API 요청에 현재 백엔드 access token을 Authorization: Bearer 로 붙인다.
// 사용자 식별은 서버가 토큰으로 하므로 userId를 쿼리·본문에 넣지 않는다.
class AuthInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.header(AUTHORIZATION) != null || request.url.isAuthEndpoint()) {
            return chain.proceed(request)
        }
        val accessToken = AuthTokenStore.getAccessToken()?.takeIf { it.isNotBlank() }
            ?: return chain.proceed(request)
        return chain.proceed(
            request.newBuilder().header(AUTHORIZATION, BEARER_PREFIX + accessToken).build()
        )
    }
}

// 보호 API가 401을 받으면 refresh token으로 세션을 갱신하고 한 번만 재시도한다.
// 동시에 여러 요청이 401을 받아도 AuthRepository.refreshSession()이 갱신을 한 번으로 합친다.
// 앱 재시작 직후처럼 access token이 메모리에 없어도 refresh token이 있으면 여기서 복구된다.
class TokenAuthenticator(
    private val refreshAccessToken: () -> String?
) : Authenticator {

    override fun authenticate(route: Route?, response: Response): Request? {
        val request = response.request
        if (request.url.isAuthEndpoint()) return null
        if (response.priorResponse != null) return null // 이미 한 번 재시도했으면 포기
        if (!AuthTokenStore.hasSession()) {
            // 갱신할 refresh token이 없으면 다시 로그인해야 한다.
            SessionExpiryNotifier.notifyExpired()
            return null
        }

        val usedToken = request.header(AUTHORIZATION)?.removePrefix(BEARER_PREFIX)
        val current = AuthTokenStore.getAccessToken()?.takeIf { it.isNotBlank() }
        // 다른 요청이 이미 갱신했다면 새 토큰으로 재시도만 한다.
        val token = if (current != null && current != usedToken) current else refreshAccessToken()
        token ?: return null

        return request.newBuilder().header(AUTHORIZATION, BEARER_PREFIX + token).build()
    }
}
