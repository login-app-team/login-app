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

// /api/auth/** 는 Bearer 자동 부착·자동 갱신 대상이 아니다.
// (카카오 교환·가입·refresh는 Bearer 없이 호출하고, logout·me는 호출부에서 헤더를 직접 넣는다.)
internal fun HttpUrl.isAuthEndpoint(): Boolean = encodedPath.contains("/auth/")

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
