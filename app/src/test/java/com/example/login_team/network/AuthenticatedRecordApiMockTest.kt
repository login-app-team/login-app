package com.example.login_team.network

import com.example.login_team.common.AuthTokenStore
import com.example.login_team.common.RecordRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger

// 기록 API가 userId 없이 Bearer access token으로 호출되고,
// 401이면 refresh 후 한 번 재시도하는지 MockWebServer로 검증한다.
class AuthenticatedRecordApiMockTest {

    private lateinit var server: MockWebServer

    private val sessionJson = { access: String, refresh: String ->
        """{"accessToken":"$access","refreshToken":"$refresh","tokenType":"Bearer","expiresIn":900,"user":{"id":"7","nickname":"n"}}"""
    }
    private val recordedContentsJson = """{"success":true,"contents":[]}"""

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
        AuthTokenStore.clear()
    }

    @Test
    fun `기록 API는 Bearer 토큰을 붙이고 userId를 보내지 않는다`() = runBlocking {
        AuthTokenStore.save("ACCESS1", "REFRESH1", "7", "n")
        server.enqueue(MockResponse().setResponseCode(200).setBody(recordedContentsJson))
        server.enqueue(MockResponse().setResponseCode(201).setBody("""{"success":true,"overallReviewId":3}"""))

        RecordRepository.getRecordedContents()
        val saved = RecordRepository.saveReview(
            5, RecordRepository.ReviewRecord(contentTitle = "t", reviewText = "좋았다", savedAt = "", emotionIndex = 0)
        )

        val list = server.takeRequest()
        assertEquals("Bearer ACCESS1", list.getHeader("Authorization"))
        assertFalse(list.path!!.contains("userId"))

        val create = server.takeRequest()
        assertTrue(saved)
        assertEquals("Bearer ACCESS1", create.getHeader("Authorization"))
        val body = create.body.readUtf8()
        assertFalse(body.contains("userId"))
        assertTrue(body.contains("\"emotionIds\":[1]"))
    }

    @Test
    fun `인증 API에는 Bearer를 자동으로 붙이지 않는다`() = runBlocking {
        AuthTokenStore.save("ACCESS1", "REFRESH1", "7", "n")
        server.enqueue(MockResponse().setResponseCode(200).setBody(sessionJson("A2", "R2")))

        ApiClient.service.kakaoLogin(KakaoLoginRequest("KAKAO_TOKEN"))

        assertNull(server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `401이면 refresh 후 새 토큰으로 한 번 재시도한다`() = runBlocking {
        AuthTokenStore.save("OLD", "REFRESH1", "7", "n")
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"success":false,"code":"INVALID_TOKEN"}"""))
        server.enqueue(MockResponse().setResponseCode(200).setBody(sessionJson("NEW", "REFRESH2")))
        server.enqueue(MockResponse().setResponseCode(200).setBody(recordedContentsJson))

        val response = ApiClient.service.getRecordedContents(size = 100)

        assertTrue(response.isSuccessful)
        assertEquals("Bearer OLD", server.takeRequest().getHeader("Authorization"))
        val refresh = server.takeRequest()
        assertTrue(refresh.path!!.endsWith("auth/token/refresh"))
        assertNull(refresh.getHeader("Authorization"))
        assertTrue(refresh.body.readUtf8().contains("\"refreshToken\":\"REFRESH1\""))
        assertEquals("Bearer NEW", server.takeRequest().getHeader("Authorization"))
        assertEquals("REFRESH2", AuthTokenStore.getRefreshToken())
    }

    @Test
    fun `앱 재시작 후 access token이 없어도 refresh token으로 복구한다`() = runBlocking {
        AuthTokenStore.save("UNUSED", "REFRESH1", "7", "n")
        // 메모리 access token만 사라진 상태를 흉내 낸다.
        val refreshOnly = AuthTokenStore.getRefreshToken()!!
        AuthTokenStore.clear()
        AuthTokenStore.save("", refreshOnly, "", "")
        server.enqueue(MockResponse().setResponseCode(401))
        server.enqueue(MockResponse().setResponseCode(200).setBody(sessionJson("NEW", "REFRESH2")))
        server.enqueue(MockResponse().setResponseCode(200).setBody(recordedContentsJson))

        val response = ApiClient.service.getRecordedContents()

        assertTrue(response.isSuccessful)
        server.takeRequest()
        server.takeRequest()
        assertEquals("Bearer NEW", server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `동시에 401을 받아도 refresh는 한 번만 호출한다`() = runBlocking {
        AuthTokenStore.save("OLD", "REFRESH1", "7", "n")
        val refreshCalls = AtomicInteger()
        val retriedTokens = Collections.synchronizedList(mutableListOf<String?>())
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (request.path!!.endsWith("auth/token/refresh")) {
                    refreshCalls.incrementAndGet()
                    Thread.sleep(200)
                    return MockResponse().setResponseCode(200).setBody(sessionJson("NEW", "REFRESH2"))
                }
                val auth = request.getHeader("Authorization")
                if (auth == "Bearer OLD") return MockResponse().setResponseCode(401)
                retriedTokens.add(auth)
                return MockResponse().setResponseCode(200).setBody(recordedContentsJson)
            }
        }

        val results = (1..4).map { async(kotlinx.coroutines.Dispatchers.IO) { ApiClient.service.getRecordedContents() } }.awaitAll()

        assertTrue(results.all { it.isSuccessful })
        assertEquals(1, refreshCalls.get())
        assertEquals(List(4) { "Bearer NEW" }, retriedTokens.toList())
    }

    @Test
    fun `refresh 실패 시 재시도하지 않고 401을 그대로 돌려준다`() = runBlocking {
        AuthTokenStore.save("OLD", "REFRESH1", "7", "n")
        server.enqueue(MockResponse().setResponseCode(401))
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"success":false,"code":"INVALID_REFRESH_TOKEN"}"""))

        val response = ApiClient.service.getRecordedContents()

        assertEquals(401, response.code())
        assertEquals(2, server.requestCount)
        assertFalse(AuthTokenStore.hasSession())
    }

    @Test
    fun `총평 수정 시 감정을 바꾸지 않으면 emotionIds를 생략해 기존 감정을 보존한다`() = runBlocking {
        AuthTokenStore.save("ACCESS1", "REFRESH1", "7", "n")
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"success":true,"overallReviewId":9}"""))

        val ok = RecordRepository.updateReview(
            9, RecordRepository.ReviewRecord(contentTitle = "t", reviewText = "수정", savedAt = "", emotionIndex = 2), 2
        )

        assertTrue(ok)
        val body = server.takeRequest().body.readUtf8()
        assertTrue(body.contains("\"reviewText\":\"수정\""))
        assertFalse(body.contains("emotionIds"))
    }

    @Test
    fun `총평 감정 변경 규칙`() {
        assertNull(RecordRepository.reviewEmotionIdsForUpdate(2, 2))
        assertNull(RecordRepository.reviewEmotionIdsForUpdate(-1, -1))
        assertEquals(listOf(5), RecordRepository.reviewEmotionIdsForUpdate(4, 0))
        assertEquals(emptyList<Int>(), RecordRepository.reviewEmotionIdsForUpdate(-1, 0))
    }
}
