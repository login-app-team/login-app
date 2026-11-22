package com.example.login_team.network

import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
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

    // ─── 구글 로그인 (FRONT_GOOGLE_LOGIN.md) ───
    @POST("auth/social/google")
    suspend fun googleLogin(
        @Body body: GoogleLoginRequest
    ): Response<AuthSessionBody>

    // ─── 네이버 로그인 (FRONT_NAVER_LOGIN.md) ───
    @POST("auth/social/naver")
    suspend fun naverLogin(
        @Body body: NaverLoginRequest
    ): Response<AuthSessionBody>

    // ─── 이메일 로그인/가입/재설정 (FRONT_EMAIL_LOGIN.md) ───
    @POST("auth/email/signup/send-code")
    suspend fun emailSignupSendCode(@Body body: EmailRequest): Response<EmailCodeSentBody>

    @POST("auth/email/signup/verify-code")
    suspend fun emailSignupVerifyCode(@Body body: EmailCodeVerifyRequest): Response<EmailVerificationTokenBody>

    @POST("auth/email/signup")
    suspend fun emailSignup(@Body body: EmailSignupRequest): Response<AuthSessionBody>

    @POST("auth/email/login")
    suspend fun emailLogin(@Body body: EmailLoginRequest): Response<AuthSessionBody>

    @POST("auth/email/password/send-code")
    suspend fun emailPasswordSendCode(@Body body: EmailRequest): Response<EmailCodeSentBody>

    @POST("auth/email/password/verify-code")
    suspend fun emailPasswordVerifyCode(@Body body: EmailCodeVerifyRequest): Response<EmailVerificationTokenBody>

    @POST("auth/email/password/reset")
    suspend fun emailPasswordReset(@Body body: EmailPasswordResetRequest): Response<SuccessResponse>

    @POST("auth/token/refresh")
    suspend fun refreshToken(
        @Body body: TokenRefreshRequest
    ): Response<AuthSessionBody>

    @POST("auth/logout")
    suspend fun logout(
        @Header("Authorization") authorization: String,
        @Body body: Map<String, String> = emptyMap()
    ): Response<LogoutResponse>

    // Authorization은 AuthInterceptor가 자동으로 붙인다 (401이면 refresh 후 재시도도 자동).
    @GET("auth/me")
    suspend fun getMe(): Response<MeResponse>

    @PATCH("auth/me")
    suspend fun updateMe(
        @Body body: ProfileUpdateRequest
    ): Response<MeResponse>

    @DELETE("auth/me")
    suspend fun deleteMe(): Response<SuccessResponse>

    // ─── 프로필 사진 (FRONT_PROFILE_IMAGE_UPLOAD.md) ───
    // 파트 이름은 "image" 하나만, 응답은 GET/PATCH auth/me와 같은 MeResponse.
    @Multipart
    @POST("auth/me/profile-image")
    suspend fun uploadProfileImage(
        @Part image: MultipartBody.Part
    ): Response<MeResponse>

    @DELETE("auth/me/profile-image")
    suspend fun deleteProfileImage(): Response<MeResponse>

    // ─── 홈 ───
    @GET("home")
    suspend fun getHome(
        @Query("layout") layout: String? = null,
        // 이전에 받은 줄 제목 titleId들(쉼표 구분). 서버가 같은 문구를 반복하지 않게 참고한다.
        @Query("prevTitleIds") prevTitleIds: String? = null
    ): Response<HomeResponse>

    // ─── 추천 탭 (FRONT_HOME_EXPLORE.md) ───
    @GET("recommendations/explore")
    suspend fun getExploreRecommendations(
        @Query("prevTitleIds") prevTitleIds: String? = null
    ): Response<ExploreResponse>

    // ─── 온보딩 ───
    @GET("onboarding")
    suspend fun getOnboarding(): Response<OnboardingStateResponse>

    @PUT("onboarding")
    suspend fun putOnboarding(
        @Body body: OnboardingPreferences
    ): Response<OnboardingStateResponse>

    @GET("onboarding/options")
    suspend fun getOnboardingOptions(
        @Query("contentQuery") contentQuery: String? = null,
        @Query("contentType") contentType: String? = null,
        @Query("page") page: Int? = null,
        @Query("size") size: Int? = null
    ): Response<OnboardingOptionsResponse>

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

    // ─── 좋아요 ───
    @GET("favorites")
    suspend fun getFavorites(): Response<FavoritesResponse>

    @GET("contents/{contentId}/user-state")
    suspend fun getUserState(
        @Path("contentId") contentId: Int
    ): Response<UserStateResponse>

    @PUT("contents/{contentId}/user-state")
    suspend fun updateUserState(
        @Path("contentId") contentId: Int,
        @Body body: UpdateFavoriteRequest
    ): Response<UserStateResponse>

    // ─── 콘텐츠 상세(출연진 등, 인증 불필요) ───
    // contentId는 내부 DB ID를 우선 조회하고, 없으면 TMDB ID로 해석한다.
    @GET("contents/{contentType}/{contentId}/detail")
    suspend fun getContentDetailPage(
        @Path("contentType") contentType: String,
        @Path("contentId") contentId: Int
    ): Response<ContentDetailPageResponse>

    // ─── 최근 본 콘텐츠 ───
    // RECENT_CONTENT_ENABLED가 서버에서 꺼져 있으면 503(RECENT_CONTENT_DISABLED)일 수 있다.
    @GET("recent-contents")
    suspend fun getRecentContents(@Query("limit") limit: Int? = null): Response<RecentContentsResponse>

    // 상세 화면 표시 성공 후 호출. 본문 없음(additionalProperties:false, maxProperties:0).
    @PUT("contents/{contentId}/view-history")
    suspend fun recordContentView(@Path("contentId") contentId: Int): Response<ViewHistoryResponse>

    // ─── 감정 chip 옵션 ───
    @GET("emotions")
    suspend fun getEmotions(): Response<EmotionsResponse>

    // ─── 명장면 기록 ───
    @GET("contents/{contentId}/scene-records")
    suspend fun getSceneRecords(
        @Path("contentId") contentId: Int,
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
        @Path("contentId") contentId: Int
    ): Response<ContentRecordsResponse>

    // ─── 아카이빙: 기록이 있는 콘텐츠 목록 ───
    @GET("records/contents")
    suspend fun getRecordedContents(
        @Query("archiveStatus") archiveStatus: String? = null,
        @Query("page") page: Int? = null,
        @Query("size") size: Int? = null
    ): Response<RecordedContentsResponse>

    // ─── 아카이빙: 총평 없이 기록 완료 처리 (FRONT_ARCHIVE_COMPLETE.md) ───
    @PUT("contents/{contentId}/archive-status")
    suspend fun updateArchiveStatus(
        @Path("contentId") contentId: Int,
        @Body body: ArchiveStatusUpdateRequest
    ): Response<ArchiveStatusUpdateResponse>

    // ─── 챗봇 (CHAT_API_SPEC.md) ───
    // 응답이 10~20초 걸릴 수 있어 ApiClient.chatService(읽기 타임아웃 60초)로만 호출한다.
    @POST("chat")
    suspend fun chat(
        @Body body: ChatRequest
    ): Response<ChatResponse>
}
