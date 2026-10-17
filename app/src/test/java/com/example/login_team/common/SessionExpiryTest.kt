package com.example.login_team.common

import com.example.login_team.network.ApiClient
import com.example.login_team.tour.StartDestination
import com.example.login_team.tour.startDestination
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

// 세션 만료 알림이 필요한 경우에만, 한 번만 발생하는지 검증한다.
// 실제 화면 이동은 Activity가 필요해 JVM 테스트로 확인할 수 없으므로
// 메인 스레드 전달 지점을 카운터로 바꿔 "알림 횟수"만 센다.
class SessionExpiryTest {

    private lateinit var server: MockWebServer
    private val notifications = AtomicInteger()

    private val invalidRefreshJson = """{"success":false,"code":"INVALID_REFRESH_TOKEN","message":"INVALID_REFRESH_TOKEN"}"""
    private val sessionJson = """{"accessToken":"A2","refreshToken":"R2","tokenType":"Bearer","expiresIn":900,"user":{"id":"7","nickname":"n"}}"""
    private val contentsJson = """{"success":true,"contents":[]}"""

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        ApiClient.setBaseUrlForTesting(server.url("/").toString())
        AuthTokenStore.clear()
        SessionExpiryNotifier.resetForTesting()
        SessionExpiryNotifier.setMainDispatcherForTesting { notifications.incrementAndGet() }
    }

    @After
    fun tearDown() {
        server.shutdown()
        ApiClient.resetBaseUrlForTesting()
        AuthTokenStore.clear()
        SessionExpiryNotifier.resetForTesting()
    }

    // 1
    @Test
    fun `refresh가 INVALID_REFRESH_TOKEN이면 세션을 지우고 만료 알림을 1번 보낸다`() = runBlocking {
        AuthTokenStore.save("OLD", "R1", "7", "n")
        server.enqueue(MockResponse().setResponseCode(401))
        server.enqueue(MockResponse().setResponseCode(401).setBody(invalidRefreshJson))

        val response = ApiClient.service.getRecordedContents()

        assertEquals(401, response.code())
        assertFalse(AuthTokenStore.hasSession())
        assertEquals(1, notifications.get())
    }

    // 2
    @Test
    fun `동시에 401이 4건 나도 만료 알림은 1번이다`() = runBlocking {
        AuthTokenStore.save("OLD", "R1", "7", "n")
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                if (request.path!!.endsWith("auth/token/refresh")) {
                    Thread.sleep(200)
                    MockResponse().setResponseCode(401).setBody(invalidRefreshJson)
                } else {
                    MockResponse().setResponseCode(401)
                }
        }

        val results = (1..4).map { async(Dispatchers.IO) { ApiClient.service.getRecordedContents() } }.awaitAll()

        assertTrue(results.all { it.code() == 401 })
        assertEquals(1, notifications.get())
    }

    // 3-a: 서버 일시 오류(5xx)로 refresh 실패 → 세션 유지, 알림 없음
    @Test
    fun `refresh가 서버 오류로 실패하면 세션을 유지하고 알림을 보내지 않는다`() = runBlocking {
        AuthTokenStore.save("OLD", "R1", "7", "n")
        server.enqueue(MockResponse().setResponseCode(401))
        server.enqueue(MockResponse().setResponseCode(503).setBody("""{"success":false,"code":"SERVICE_UNAVAILABLE"}"""))

        val response = ApiClient.service.getRecordedContents()

        assertEquals(401, response.code())
        assertTrue(AuthTokenStore.hasSession())
        assertEquals(0, notifications.get())
    }

    // 3-b: refresh 요청이 연결 단계에서 끊기면(IOException) AuthRepository가 NetworkError로 처리 →
    // 세션 유지, 알림 없음, 원래 401을 그대로 돌려준다.
    @Test
    fun `refresh가 네트워크 오류로 실패하면 세션을 유지하고 알림을 보내지 않는다`() = runBlocking {
        AuthTokenStore.save("OLD", "R1", "7", "n")
        server.enqueue(MockResponse().setResponseCode(401))
        // OkHttp가 연결 실패를 한 번 자동 재시도할 수 있어 끊김 응답을 두 개 넣는다.
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))

        val response = ApiClient.service.getRecordedContents()

        assertEquals(401, response.code())
        assertTrue(AuthTokenStore.hasSession())
        assertEquals("R1", AuthTokenStore.getRefreshToken())
        assertEquals(0, notifications.get())
    }

    @Test
    fun `refreshSession은 네트워크 오류를 NetworkError로 돌려준다`() = runBlocking {
        AuthTokenStore.save("OLD", "R1", "7", "n")
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))

        val result = AuthRepository.refreshSession()

        assertTrue(result is AuthRepository.AuthResult.NetworkError)
        assertTrue(AuthTokenStore.hasSession())
        assertEquals(0, notifications.get())
    }

    @Test
    fun `refresh가 401 INVALID_TOKEN이어도 세션을 지우고 만료 알림을 1번 보낸다`() = runBlocking {
        AuthTokenStore.save("OLD", "R1", "7", "n")
        server.enqueue(MockResponse().setResponseCode(401))
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"success":false,"code":"INVALID_TOKEN","message":"INVALID_TOKEN"}"""))

        val response = ApiClient.service.getRecordedContents()

        assertEquals(401, response.code())
        assertFalse(AuthTokenStore.hasSession())
        assertEquals(1, notifications.get())
    }

    // 현재 동작 고정: 401이 아닌 4xx는 세션을 유지하고 알림을 보내지 않는다(원래 요청의 401을 그대로 반환).
    @Test
    fun `refresh가 400이면 세션을 유지하고 알림을 보내지 않는다`() = runBlocking {
        AuthTokenStore.save("OLD", "R1", "7", "n")
        server.enqueue(MockResponse().setResponseCode(401))
        server.enqueue(MockResponse().setResponseCode(400).setBody("""{"success":false,"code":"INVALID_JSON","message":"INVALID_JSON"}"""))

        val response = ApiClient.service.getRecordedContents()

        assertEquals(401, response.code())
        assertEquals(2, server.requestCount) // 재시도 없음
        assertTrue(AuthTokenStore.hasSession())
        assertEquals("R1", AuthTokenStore.getRefreshToken())
        assertEquals(0, notifications.get())
    }

    // 4
    @Test
    fun `직접 로그아웃하면 이후 401이 나도 만료 알림을 보내지 않는다`() = runBlocking {
        AuthTokenStore.save("A1", "R1", "7", "n")
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"success":true}"""))
        server.enqueue(MockResponse().setResponseCode(401)) // 로그아웃 뒤 남아 있던 요청

        AuthRepository.logout()
        ApiClient.service.getRecordedContents()

        assertFalse(AuthTokenStore.hasSession())
        assertEquals(0, notifications.get())
    }

    // 5
    @Test
    fun `새 세션이 저장되면 다음 만료를 다시 알린다`() = runBlocking {
        AuthTokenStore.save("OLD", "R1", "7", "n")
        server.enqueue(MockResponse().setResponseCode(401))
        server.enqueue(MockResponse().setResponseCode(401).setBody(invalidRefreshJson))
        ApiClient.service.getRecordedContents()
        assertEquals(1, notifications.get())

        // 다시 로그인 (세션 저장 → reset)
        server.enqueue(MockResponse().setResponseCode(200).setBody(sessionJson))
        AuthRepository.kakaoLogin("KAKAO_TOKEN")
        assertTrue(AuthTokenStore.hasSession())

        server.enqueue(MockResponse().setResponseCode(401))
        server.enqueue(MockResponse().setResponseCode(401).setBody(invalidRefreshJson))
        ApiClient.service.getRecordedContents()

        assertEquals(2, notifications.get())
    }

    @Test
    fun `refresh token 없이 보호 API가 401이면 만료 알림을 보낸다`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(401))

        val response = ApiClient.service.getRecordedContents()

        assertEquals(401, response.code())
        assertEquals(1, server.requestCount) // refresh 시도 없음
        assertEquals(1, notifications.get())
    }

    @Test
    fun `refresh 성공 시에는 알림을 보내지 않는다`() = runBlocking {
        AuthTokenStore.save("OLD", "R1", "7", "n")
        server.enqueue(MockResponse().setResponseCode(401))
        server.enqueue(MockResponse().setResponseCode(200).setBody(sessionJson))
        server.enqueue(MockResponse().setResponseCode(200).setBody(contentsJson))

        assertTrue(ApiClient.service.getRecordedContents().isSuccessful)
        assertEquals(0, notifications.get())
    }

    // 6
    // 투어/온보딩 웰컴 화면은 더 이상 쓰지 않는다: 세션이 있으면 홈, 없으면 항상 로그인(카카오) 화면.
    @Test
    fun `시작 분기 - 세션이 있으면 홈, 없으면 로그인 화면`() {
        assertEquals(StartDestination.HOME, startDestination(hasSession = true, tourCompleted = true))
        assertEquals(StartDestination.HOME, startDestination(hasSession = true, tourCompleted = false))
        assertEquals(StartDestination.LOGIN, startDestination(hasSession = false, tourCompleted = true))
        assertEquals(StartDestination.LOGIN, startDestination(hasSession = false, tourCompleted = false))
    }
}
