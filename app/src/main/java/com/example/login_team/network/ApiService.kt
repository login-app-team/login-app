package com.example.login_team.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface ApiService {

    // ─── 카카오 로그인/회원가입 (KAKAO_LOGIN_SIGNUP_API_SPEC.md) ───
    @POST("auth/social/kakao")
    suspend fun kakaoLogin(
        @Body body: KakaoLoginRequest
    ): Response<AuthSessionBody>

    @POST("auth/social/signup")
    suspend fun socialSignup(
        @Body body: SocialSignupRequest
    ): Response<AuthSessionBody>

    @POST("auth/token/refresh")
    suspend fun refreshToken(
        @Body body: TokenRefreshRequest
    ): Response<AuthSessionBody>

    @POST("auth/logout")
    suspend fun logout(
        @Header("Authorization") authorization: String,
        @Body body: Map<String, String> = emptyMap()
    ): Response<LogoutResponse>

    @GET("auth/me")
    suspend fun getMe(
        @Header("Authorization") authorization: String
    ): Response<MeResponse>

    @GET("contents")
    suspend fun getContents(
        @Query("query") query: String? = null,
        @Query("contentType") contentType: String? = null,
        @Query("page") page: Int? = null,
        @Query("size") size: Int? = null,
        @Query("sort") sort: String? = null,
        @Query("genre") genre: String? = null,
        @Query("platform") platform: String? = null
    ): Response<ContentsResponse>

    // ─── 감정 chip 옵션 ───
    @GET("emotions")
    suspend fun getEmotions(): Response<EmotionsResponse>

    // ─── 명장면 기록 ───
    @GET("contents/{contentId}/scene-records")
    suspend fun getSceneRecords(
        @Path("contentId") contentId: Int,
        @Query("userId") userId: Int? = null,
        @Query("page") page: Int? = null,
        @Query("size") size: Int? = null
    ): Response<SceneRecordsListResponse>

    @POST("contents/{contentId}/scene-records")
    suspend fun createSceneRecord(
        @Path("contentId") contentId: Int,
        @Body body: SceneRecordCreateRequest
    ): Response<SceneRecordIdResponse>

    @PATCH("scene-records/{sceneRecordId}")
    suspend fun updateSceneRecord(
        @Path("sceneRecordId") sceneRecordId: Int,
        @Body body: SceneRecordUpdateRequest
    ): Response<SceneRecordIdResponse>

    @DELETE("scene-records/{sceneRecordId}")
    suspend fun deleteSceneRecord(
        @Path("sceneRecordId") sceneRecordId: Int
    ): Response<SceneRecordIdResponse>

    // ─── 총평 ───
    @GET("contents/{contentId}/overall-reviews")
    suspend fun getOverallReviews(
        @Path("contentId") contentId: Int,
        @Query("userId") userId: Int? = null,
        @Query("page") page: Int? = null,
        @Query("size") size: Int? = null
    ): Response<OverallReviewsListResponse>

    @POST("contents/{contentId}/overall-reviews")
    suspend fun createOverallReview(
        @Path("contentId") contentId: Int,
        @Body body: OverallReviewCreateRequest
    ): Response<OverallReviewIdResponse>

    @PATCH("overall-reviews/{overallReviewId}")
    suspend fun updateOverallReview(
        @Path("overallReviewId") overallReviewId: Int,
        @Body body: OverallReviewUpdateRequest
    ): Response<OverallReviewIdResponse>

    @DELETE("overall-reviews/{overallReviewId}")
    suspend fun deleteOverallReview(
        @Path("overallReviewId") overallReviewId: Int
    ): Response<OverallReviewIdResponse>

    // ─── 회차별 기록 ───
    @GET("contents/{contentId}/episode-records")
    suspend fun getEpisodeRecords(
        @Path("contentId") contentId: Int,
        @Query("userId") userId: Int? = null,
        @Query("episodeNumber") episodeNumber: Int? = null,
        @Query("page") page: Int? = null,
        @Query("size") size: Int? = null
    ): Response<EpisodeRecordsListResponse>

    @POST("contents/{contentId}/episode-records")
    suspend fun createEpisodeRecord(
        @Path("contentId") contentId: Int,
        @Body body: EpisodeRecordCreateRequest
    ): Response<EpisodeRecordIdResponse>

    @PATCH("episode-records/{episodeRecordId}")
    suspend fun updateEpisodeRecord(
        @Path("episodeRecordId") episodeRecordId: Int,
        @Body body: EpisodeRecordUpdateRequest
    ): Response<EpisodeRecordIdResponse>

    @DELETE("episode-records/{episodeRecordId}")
    suspend fun deleteEpisodeRecord(
        @Path("episodeRecordId") episodeRecordId: Int
    ): Response<EpisodeRecordIdResponse>

    // ─── 콘텐츠 상세용 통합 레코드 조회 ───
    @GET("contents/{contentId}/records")
    suspend fun getContentRecords(
        @Path("contentId") contentId: Int,
        @Query("userId") userId: Int? = null
    ): Response<ContentRecordsResponse>

    // ─── 아카이빙: 기록이 있는 콘텐츠 목록 ───
    @GET("records/contents")
    suspend fun getRecordedContents(
        @Query("userId") userId: Int,
        @Query("page") page: Int? = null,
        @Query("size") size: Int? = null
    ): Response<RecordedContentsResponse>
}
