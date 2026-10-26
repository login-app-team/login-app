package com.example.login_team.network

import com.example.login_team.common.AuthRepository
import com.example.login_team.common.AuthTokenStore
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

// 서버가 아직 QA 배포되지 않은 상태라 KAKAO_LOGIN_SIGNUP_API_SPEC.md에 적힌 요청/응답 계약을
// MockWebServer로 흉내 내어 AuthRepository/ApiService 연동을 검증한다.
class AuthApiMockTest {

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        ApiClient.setBaseUrlForTesting(server.url("/").toString())
        AuthTokenStore.clear()
    }

    @After
    fun tearDown() {
        server.shutdown()
        ApiClient.resetBaseUrlForTesting()
    }

    // ─── POST /api/auth/social/kakao ───

    @Test
    fun `kakaoLogin - 신규 사용자면 NeedsSignup을 반환한다`() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"requiresSignup":true,"socialSignupToken":"SIGNUP_TOKEN_1","expiresIn":600,"requiredFields":["nickname"]}"""
            )
        )

        val result = AuthRepository.kakaoLogin("KAKAO_TOKEN")

        val success = result as AuthRepository.AuthResult.Success
        val outcome = success.data as AuthRepository.SocialLoginOutcome.NeedsSignup
        assertEquals("SIGNUP_TOKEN_1", outcome.info.socialSignupToken)
        assertEquals(600, outcome.info.expiresIn)
        assertEquals(listOf("nickname"), outcome.info.requiredFields)
        // 가입 전 단계이므로 세션이 저장되면 안 된다.
        assertNull(AuthTokenStore.getAccessToken())

        val recorded = server.takeRequest()
        assertEquals("POST", recorded.method)
        assertTrue(recorded.path!!.endsWith("auth/social/kakao"))
        assertTrue(recorded.body.readUtf8().contains("\"accessToken\":\"KAKAO_TOKEN\""))
    }

    @Test
    fun `kakaoLogin - 기존 회원이면 세션을 저장한다`() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"accessToken":"ACCESS1","refreshToken":"REFRESH1","tokenType":"Bearer","expiresIn":900,"user":{"id":"7","nickname":"릿컷사용자"}}"""
            )
        )

        val result = AuthRepository.kakaoLogin("KAKAO_TOKEN")

        val success = result as AuthRepository.AuthResult.Success
        val outcome = success.data as AuthRepository.SocialLoginOutcome.LoggedIn
        assertEquals("7", outcome.session.userId)
        assertEquals("ACCESS1", AuthTokenStore.getAccessToken())
        assertEquals("REFRESH1", AuthTokenStore.getRefreshToken())
    }

    @Test
    fun `kakaoLogin - 401 INVALID_SOCIAL_CREDENTIAL을 code로 구분한다`() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(401).setBody(
                """{"success":false,"code":"INVALID_SOCIAL_CREDENTIAL","message":"INVALID_SOCIAL_CREDENTIAL"}"""
            )
        )

        val result = AuthRepository.kakaoLogin("BAD_TOKEN") as AuthRepository.AuthResult.ApiError

        assertEquals(401, result.httpCode)
        assertEquals("INVALID_SOCIAL_CREDENTIAL", result.code)
        assertNull(AuthTokenStore.getAccessToken())
    }

    // ─── POST /api/auth/social/signup ───

    @Test
    fun `socialSignup - 성공 시 세션을 저장한다`() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(201).setBody(
                """{"accessToken":"ACCESS2","refreshToken":"REFRESH2","tokenType":"Bearer","expiresIn":900,"user":{"id":"7","nickname":"릿컷사용자"}}"""
            )
        )

        val result = AuthRepository.socialSignup("SIGNUP_TOKEN_1", "릿컷사용자")

        val success = result as AuthRepository.AuthResult.Success
        assertEquals("ACCESS2", success.data.accessToken)
        assertEquals("ACCESS2", AuthTokenStore.getAccessToken())

        val recorded = server.takeRequest()
        val sentBody = recorded.body.readUtf8()
        assertTrue(sentBody.contains("\"socialSignupToken\":\"SIGNUP_TOKEN_1\""))
        assertTrue(sentBody.contains("\"nickname\":\"릿컷사용자\""))
    }

    @Test
    fun `socialSignup - 닉네임 중복이면 409 NICKNAME_UNAVAILABLE이다`() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(409).setBody(
                """{"success":false,"code":"NICKNAME_UNAVAILABLE","message":"NICKNAME_UNAVAILABLE"}"""
            )
        )

        val result = AuthRepository.socialSignup("SIGNUP_TOKEN_1", "중복닉네임") as AuthRepository.AuthResult.ApiError

        assertEquals(409, result.httpCode)
        assertEquals("NICKNAME_UNAVAILABLE", result.code)
        assertNull(AuthTokenStore.getAccessToken())
    }

    // ─── POST /api/auth/token/refresh ───

    @Test
    fun `refreshSession - 성공하면 refresh token을 새 값으로 교체한다`() = runBlocking {
        AuthTokenStore.save("OLD_ACCESS", "OLD_REFRESH", "7", "릿컷사용자")
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"accessToken":"NEW_ACCESS","refreshToken":"NEW_REFRESH","tokenType":"Bearer","expiresIn":900,"user":{"id":"7","nickname":"릿컷사용자"}}"""
            )
        )

        val result = AuthRepository.refreshSession()

        val success = result as AuthRepository.AuthResult.Success
        assertEquals("NEW_ACCESS", success.data.accessToken)
        assertEquals("NEW_ACCESS", AuthTokenStore.getAccessToken())
        assertEquals("NEW_REFRESH", AuthTokenStore.getRefreshToken())

        val recorded = server.takeRequest()
        assertTrue(recorded.body.readUtf8().contains("\"refreshToken\":\"OLD_REFRESH\""))
    }

    @Test
    fun `refreshSession - 401 INVALID_REFRESH_TOKEN이면 로컬 세션을 지운다`() = runBlocking {
        AuthTokenStore.save("OLD_ACCESS", "OLD_REFRESH", "7", "릿컷사용자")
        server.enqueue(
            MockResponse().setResponseCode(401).setBody(
                """{"success":false,"code":"INVALID_REFRESH_TOKEN","message":"INVALID_REFRESH_TOKEN"}"""
            )
        )

        val result = AuthRepository.refreshSession() as AuthRepository.AuthResult.ApiError

        assertEquals("INVALID_REFRESH_TOKEN", result.code)
        assertFalse(AuthTokenStore.hasSession())
        assertNull(AuthTokenStore.getAccessToken())
    }

    @Test
    fun `refreshSession - 동시에 여러 번 호출해도 서버에는 한 번만 요청한다`() = runBlocking {
        AuthTokenStore.save("OLD_ACCESS", "OLD_REFRESH", "7", "릿컷사용자")
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"accessToken":"NEW_ACCESS","refreshToken":"NEW_REFRESH","tokenType":"Bearer","expiresIn":900,"user":{"id":"7","nickname":"릿컷사용자"}}"""
            )
        )

        val first = async { AuthRepository.refreshSession() }
        val second = async { AuthRepository.refreshSession() }
        val r1 = first.await() as AuthRepository.AuthResult.Success
        val r2 = second.await() as AuthRepository.AuthResult.Success

        assertEquals("NEW_ACCESS", r1.data.accessToken)
        assertEquals("NEW_ACCESS", r2.data.accessToken)
        assertEquals(1, server.requestCount)
    }

    // ─── POST /api/auth/logout ───

    @Test
    fun `logout - 세션이 있으면 Bearer 헤더로 서버 세션을 폐기한다`() = runBlocking {
        AuthTokenStore.save("ACCESS1", "REFRESH1", "7", "릿컷사용자")
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"success":true}"""))

        val result = AuthRepository.logout()

        assertTrue(result is AuthRepository.AuthResult.Success)
        assertNull(AuthTokenStore.getAccessToken())
        assertFalse(AuthTokenStore.hasSession())

        val recorded = server.takeRequest()
        assertEquals("Bearer ACCESS1", recorded.getHeader("Authorization"))
    }

    @Test
    fun `logout - 세션이 없으면 네트워크를 호출하지 않는다`() = runBlocking {
        val result = AuthRepository.logout()

        assertTrue(result is AuthRepository.AuthResult.Success)
        assertEquals(0, server.requestCount)
    }

    // ─── GET /api/auth/me ───

    @Test
    fun `getMe - 세션이 있으면 사용자 정보를 반환한다`() = runBlocking {
        AuthTokenStore.save("ACCESS1", "REFRESH1", "7", "릿컷사용자")
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"user":{"id":"7","nickname":"릿컷사용자"}}"""))

        val result = AuthRepository.getMe() as AuthRepository.AuthResult.Success

        assertEquals("7", result.data.id)
        assertEquals("릿컷사용자", result.data.nickname)
        val recorded = server.takeRequest()
        assertEquals("Bearer ACCESS1", recorded.getHeader("Authorization"))
    }

    // Authorization은 AuthInterceptor가 붙이므로, 세션이 없으면 헤더 없이 호출되고 서버의 401을 그대로 받는다
    // (TokenAuthenticator는 저장된 refresh token이 없으면 재시도하지 않는다).
    @Test
    fun `getMe - 세션이 없으면 Authorization 없이 호출하고 서버 401을 그대로 반환한다`() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(401).setBody(
                """{"success":false,"code":"AUTHENTICATION_REQUIRED","message":"AUTHENTICATION_REQUIRED"}"""
            )
        )

        val result = AuthRepository.getMe() as AuthRepository.AuthResult.ApiError

        assertEquals("AUTHENTICATION_REQUIRED", result.code)
        val recorded = server.takeRequest()
        assertNull(recorded.getHeader("Authorization"))
    }

    @Test
    fun `getMe - 429 RATE_LIMITED 오류 코드를 파싱한다`() = runBlocking {
        AuthTokenStore.save("ACCESS1", "REFRESH1", "7", "릿컷사용자")
        server.enqueue(
            MockResponse().setResponseCode(429).setBody(
                """{"success":false,"code":"RATE_LIMITED","message":"RATE_LIMITED"}"""
            )
        )

        val result = AuthRepository.getMe() as AuthRepository.AuthResult.ApiError

        assertEquals(429, result.httpCode)
        assertEquals("RATE_LIMITED", result.code)
    }
}
