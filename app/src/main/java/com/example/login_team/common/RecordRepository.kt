package com.example.login_team.common

import android.util.Log
import com.example.login_team.network.ApiClient
import com.example.login_team.network.ArchiveStatusUpdateRequest
import com.example.login_team.network.AuthErrorBody
import com.example.login_team.network.EpisodeRecordCreateRequest
import com.example.login_team.network.EpisodeRecordUpdateRequest
import com.example.login_team.network.OverallReviewCreateRequest
import com.example.login_team.network.OverallReviewUpdateRequest
import com.example.login_team.network.RecordedContentDto
import com.example.login_team.network.SceneRecordCreateRequest
import com.example.login_team.network.SceneRecordUpdateRequest
import com.google.gson.Gson
import retrofit2.Response
import java.text.SimpleDateFormat
import java.util.*

// 명장면/총평/회차 기록을 서버 DB(RECORD_API_SPEC.md)와 통신해 저장/조회한다.
object RecordRepository {

    private const val TAG = "RecordRepository"

    private val dateFmt = SimpleDateFormat("yyyy.MM.dd", Locale.getDefault())
    // 서버가 주는 'Z' 접미사는 UTC를 의미하므로, 파싱 시 UTC로 해석해야 로컬 시간대로 올바르게 환산된다.
    // (기기 기본 시간대로 그냥 파싱하면 자정 근처 기록의 날짜가 하루 어긋날 수 있다.)
    private val isoFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.getDefault()).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    // EmotionIcons.drawables 순서(0=excited,1=interested,2=angry,3=thinking,4=sad)를
    // 서버 emotionId(1=설레요,2=인상적이에요,3=흥미로워요,4=화나요,5=슬퍼요)로 매핑.
    // interested(놀란 "와" 표정)는 인상적이에요(2), thinking(궁금한 표정)은 흥미로워요(3)로 확정.
    private val EMOTION_IDS = listOf(1, 2, 4, 3, 5)

    private fun emotionIndexToId(index: Int): Int? = EMOTION_IDS.getOrNull(index)
    private fun emotionIdToIndex(id: Int): Int = EMOTION_IDS.indexOf(id)

    // null이면 요청에서 emotionIds가 빠진다(Gson은 null 필드를 직렬화하지 않음) → 서버가 기존 감정을 유지.
    internal fun reviewEmotionIdsForUpdate(selectedIndex: Int, originalIndex: Int): List<Int>? {
        if (selectedIndex == originalIndex) return null
        return emotionIndexToId(selectedIndex)?.let { listOf(it) } ?: emptyList()
    }

    fun today(): String = dateFmt.format(Date())

    fun formatSavedAt(createdAt: String?): String {
        if (createdAt.isNullOrBlank()) return today()
        return runCatching { dateFmt.format(isoFmt.parse(createdAt)!!) }.getOrElse { today() }
    }

    // "3화" → 3, 영화("")는 null
    private fun episodeLabelToNumber(episode: String): Int? =
        episode.replace("화", "").trim().toIntOrNull()

    private fun episodeNumberToLabel(episodeNumber: Int?): String =
        if (episodeNumber == null) "" else "${episodeNumber}화"

    // "MM:SS" 또는 "H:MM:SS"(60분 이상) 한 구간을 초 단위로 변환. 분 칸은 60 이상도 들어올 수 있다
    // (HighlightRecordActivity 입력 상한 0~999분).
    private fun timePartToSeconds(part: String): Int? {
        val nums = part.split(":").mapNotNull { it.toIntOrNull() }
        return when (nums.size) {
            3 -> nums[0] * 3600 + nums[1] * 60 + nums[2]
            2 -> nums[0] * 60 + nums[1]
            else -> null
        }
    }

    // "00:12 ~ 01:34" 중 시작 시간만 초 단위로 변환
    private fun startTimeToSeconds(timeRange: String): Int {
        val startPart = timeRange.split(Regex(" [~\\-] ")).firstOrNull() ?: return 0
        return timePartToSeconds(startPart) ?: 0
    }

    // "00:12 ~ 01:34" 중 종료 시간을 초 단위로 변환. 종료 구간이 없으면(단일 "MM:SS") null.
    private fun endTimeToSeconds(timeRange: String): Int? {
        val endPart = timeRange.split(Regex(" [~\\-] ")).getOrNull(1) ?: return null
        return timePartToSeconds(endPart)
    }

    // 종료 시간이 있으면 "MM:SS ~ MM:SS", 없으면(기존에 저장된 명장면) 단일 "MM:SS" 표기.
    // 60분 넘는 값은 "H:MM:SS"로 표기(한국 드라마는 회차가 70~110분이라 넘는 경우가 흔함).
    private fun sceneTimeToLabel(start: Int, end: Int?): String {
        fun fmt(v: Int): String {
            val h = v / 3600
            val m = (v % 3600) / 60
            val s = v % 60
            return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
        }
        return if (end != null) "${fmt(start)} ~ ${fmt(end)}" else fmt(start)
    }

    data class HighlightRecord(
        val id: Int = 0,
        val contentTitle: String,
        val sceneName: String,
        val timeRange: String,
        val comment: String,
        val episode: String,
        val savedAt: String,
        val photoUri: String = "",
        // ISO-8601(UTC, 'Z') 원본 생성 시각. 드롭다운 "최신순/과거순" 정렬에만 쓴다 — 문자열
        // 그대로 비교해도 ISO-8601 형식이라 시간순 정렬이 된다(디스플레이용 savedAt은 일 단위라 부족).
        val createdAt: String = ""
    )

    data class ReviewRecord(
        val id: Int = 0,
        val contentTitle: String,
        val reviewText: String,
        val savedAt: String,
        val emotionIndex: Int = -1
    )

    data class EpisodeRecord(
        val id: Int = 0,
        val contentTitle: String,
        val episode: String,
        val note: String,
        val savedAt: String,
        val emotionIndex: Int = -1
    )

    // ─── 명장면 ───

    suspend fun saveHighlight(contentId: Int, r: HighlightRecord): Boolean {
        return try {
            // 사진은 재생 시간을 읽어내는 용도로만 쓰고 서버에는 올리지 않는다(기기 로컬 URI라
            // imageUrl로 보내도 서버가 못 읽는다).
            val response = ApiClient.service.createSceneRecord(
                contentId,
                SceneRecordCreateRequest(
                    episodeNumber = episodeLabelToNumber(r.episode),
                    sceneTitle = r.sceneName,
                    sceneTime = startTimeToSeconds(r.timeRange),
                    sceneEndTime = endTimeToSeconds(r.timeRange),
                    oneLineReview = r.comment.ifBlank { null }
                )
            )
            response.isSuccessful
        } catch (e: Exception) {
            Log.e(TAG, "saveHighlight error: ${e.message}", e)
            false
        }
    }

    suspend fun getHighlights(contentId: Int, contentTitle: String): List<HighlightRecord> {
        if (contentId <= 0) return emptyList()
        return try {
            val response = ApiClient.service.getSceneRecords(contentId)
            if (!response.isSuccessful) return emptyList()
            response.body()?.sceneRecords.orEmpty().map { dto ->
                HighlightRecord(
                    id = dto.sceneRecordId,
                    contentTitle = contentTitle,
                    sceneName = dto.sceneTitle,
                    timeRange = sceneTimeToLabel(dto.sceneTime, dto.sceneEndTime),
                    comment = dto.oneLineReview ?: "",
                    episode = episodeNumberToLabel(dto.episodeNumber),
                    savedAt = formatSavedAt(dto.createdAt),
                    photoUri = dto.imageUrl ?: "",
                    createdAt = dto.createdAt ?: ""
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "getHighlights error: ${e.message}", e)
            emptyList()
        }
    }

    suspend fun updateHighlight(sceneRecordId: Int, updated: HighlightRecord): Boolean {
        return try {
            val response = ApiClient.service.updateSceneRecord(
                sceneRecordId,
                SceneRecordUpdateRequest(
                    episodeNumber = episodeLabelToNumber(updated.episode),
                    sceneTitle = updated.sceneName,
                    sceneTime = startTimeToSeconds(updated.timeRange),
                    sceneEndTime = endTimeToSeconds(updated.timeRange),
                    oneLineReview = updated.comment.ifBlank { null }
                )
            )
            response.isSuccessful
        } catch (e: Exception) {
            Log.e(TAG, "updateHighlight error: ${e.message}", e)
            false
        }
    }

    suspend fun deleteHighlight(sceneRecordId: Int): Boolean {
        return try {
            val response = ApiClient.service.deleteSceneRecord(sceneRecordId)
            response.isSuccessful
        } catch (e: Exception) {
            Log.e(TAG, "deleteHighlight error: ${e.message}", e)
            false
        }
    }

    // 드래그로 바뀐 순서를 서버에 저장한다. 화면에 보이는 순서(0부터)로 각 기록의 displayOrder를
    // 다시 매긴다. 순서만 바뀐 요청은 updated_at을 건드리지 않으므로 홈 화면의 "최근 기록"에는
    // 영향이 없다(백엔드 RECORD_API_SPEC.md 참고).
    suspend fun reorderHighlights(orderedIds: List<Int>): Boolean {
        return try {
            orderedIds.forEachIndexed { index, id ->
                ApiClient.service.updateSceneRecord(id, SceneRecordUpdateRequest(displayOrder = index))
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "reorderHighlights error: ${e.message}", e)
            false
        }
    }

    // ─── 총평 ───

    suspend fun saveReview(contentId: Int, r: ReviewRecord): Boolean {
        return try {
            val emotionId = emotionIndexToId(r.emotionIndex)
            val response = ApiClient.service.createOverallReview(
                contentId,
                OverallReviewCreateRequest(
                    reviewText = r.reviewText,
                    emotionIds = if (emotionId != null) listOf(emotionId) else null
                )
            )
            response.isSuccessful
        } catch (e: Exception) {
            Log.e(TAG, "saveReview error: ${e.message}", e)
            false
        }
    }

    suspend fun getReviews(contentId: Int, contentTitle: String): List<ReviewRecord> {
        if (contentId <= 0) return emptyList()
        return try {
            val response = ApiClient.service.getOverallReviews(contentId)
            if (!response.isSuccessful) return emptyList()
            response.body()?.overallReviews.orEmpty().map { dto ->
                ReviewRecord(
                    id = dto.overallReviewId,
                    contentTitle = contentTitle,
                    reviewText = dto.reviewText,
                    savedAt = formatSavedAt(dto.createdAt),
                    emotionIndex = dto.emotionIds.firstOrNull()?.let { emotionIdToIndex(it) } ?: -1
                )
            }.reversed()
        } catch (e: Exception) {
            Log.e(TAG, "getReviews error: ${e.message}", e)
            emptyList()
        }
    }

    // 화면은 감정 하나만 보여 주지만 서버 총평에는 emotionIds가 여러 개 있을 수 있다.
    // 감정을 바꾸지 않았으면 emotionIds를 생략해 서버의 기존 감정 전체를 보존하고(RECORD_API_SPEC 5.3),
    // 사용자가 감정을 바꾼 경우에만 새로 고른 감정으로 교체한다.
    suspend fun updateReview(overallReviewId: Int, updated: ReviewRecord, originalEmotionIndex: Int): Boolean {
        return try {
            val response = ApiClient.service.updateOverallReview(
                overallReviewId,
                OverallReviewUpdateRequest(
                    reviewText = updated.reviewText,
                    emotionIds = reviewEmotionIdsForUpdate(updated.emotionIndex, originalEmotionIndex)
                )
            )
            response.isSuccessful
        } catch (e: Exception) {
            Log.e(TAG, "updateReview error: ${e.message}", e)
            false
        }
    }

    suspend fun deleteReview(overallReviewId: Int): Boolean {
        return try {
            val response = ApiClient.service.deleteOverallReview(overallReviewId)
            response.isSuccessful
        } catch (e: Exception) {
            Log.e(TAG, "deleteReview error: ${e.message}", e)
            false
        }
    }

    // ─── 회차별 기록 ───

    suspend fun saveEpisode(contentId: Int, r: EpisodeRecord): Boolean {
        return try {
            val emotionId = emotionIndexToId(r.emotionIndex)
            val response = ApiClient.service.createEpisodeRecord(
                contentId,
                EpisodeRecordCreateRequest(
                    episodeNumber = episodeLabelToNumber(r.episode) ?: 1,
                    reviewText = r.note,
                    emotionIds = if (emotionId != null) listOf(emotionId) else null
                )
            )
            response.isSuccessful
        } catch (e: Exception) {
            Log.e(TAG, "saveEpisode error: ${e.message}", e)
            false
        }
    }

    suspend fun getEpisodes(contentId: Int, contentTitle: String): List<EpisodeRecord> {
        if (contentId <= 0) return emptyList()
        return try {
            val response = ApiClient.service.getEpisodeRecords(contentId)
            if (!response.isSuccessful) return emptyList()
            response.body()?.episodeRecords.orEmpty().map { dto ->
                EpisodeRecord(
                    id = dto.episodeRecordId,
                    contentTitle = contentTitle,
                    episode = episodeNumberToLabel(dto.episodeNumber),
                    note = dto.reviewText,
                    savedAt = formatSavedAt(dto.createdAt),
                    emotionIndex = dto.emotionIds.firstOrNull()?.let { emotionIdToIndex(it) } ?: -1
                )
            }.reversed()
        } catch (e: Exception) {
            Log.e(TAG, "getEpisodes error: ${e.message}", e)
            emptyList()
        }
    }

    suspend fun updateEpisode(episodeRecordId: Int, updated: EpisodeRecord): Boolean {
        return try {
            val emotionId = emotionIndexToId(updated.emotionIndex)
            val response = ApiClient.service.updateEpisodeRecord(
                episodeRecordId,
                EpisodeRecordUpdateRequest(
                    episodeNumber = episodeLabelToNumber(updated.episode),
                    reviewText = updated.note,
                    emotionIds = if (emotionId != null) listOf(emotionId) else emptyList()
                )
            )
            response.isSuccessful
        } catch (e: Exception) {
            Log.e(TAG, "updateEpisode error: ${e.message}", e)
            false
        }
    }

    suspend fun deleteEpisode(episodeRecordId: Int): Boolean {
        return try {
            val response = ApiClient.service.deleteEpisodeRecord(episodeRecordId)
            response.isSuccessful
        } catch (e: Exception) {
            Log.e(TAG, "deleteEpisode error: ${e.message}", e)
            false
        }
    }

    // ─── 아카이빙: 기록이 있는 콘텐츠 목록 ───
    // "기록 중"/"기록 완료" 구분은 서버가 각 항목에 내려주는 archiveStatus를 그대로 쓴다
    // (총평이 있으면 COMPLETED, 명장면/회차만 있으면 IN_PROGRESS — 서버 정책).
    // 한 번에 최대 size(100)개만 오므로, 다음 페이지가 더 있으면(반환 개수 == size) 이어서 가져온다.
    suspend fun getRecordedContents(): List<RecordedContentDto> {
        val pageSize = 100
        val all = mutableListOf<RecordedContentDto>()
        return try {
            var page = 0
            while (page < 20) { // 안전장치: 비정상 응답으로 무한 루프에 빠지지 않도록 상한을 둔다.
                val response = ApiClient.service.getRecordedContents(page = page, size = pageSize)
                if (!response.isSuccessful) break
                val chunk = response.body()?.contents.orEmpty()
                all.addAll(chunk)
                if (chunk.size < pageSize) break
                page++
            }
            all
        } catch (e: Exception) {
            Log.e(TAG, "getRecordedContents error: ${e.message}", e)
            all
        }
    }

    // ─── 아카이빙: 총평 없이 기록 완료 처리 (FRONT_ARCHIVE_COMPLETE.md) ───

    sealed class ArchiveStatusResult {
        object Success : ArchiveStatusResult()
        data class ApiError(val httpCode: Int, val code: String?, val message: String?) : ArchiveStatusResult()
        data class NetworkError(val throwable: Throwable) : ArchiveStatusResult()
    }

    suspend fun completeArchive(contentId: Int): ArchiveStatusResult {
        return try {
            val response = ApiClient.service.updateArchiveStatus(
                contentId,
                ArchiveStatusUpdateRequest(completed = true)
            )
            if (response.isSuccessful) ArchiveStatusResult.Success else archiveApiError(response)
        } catch (e: Exception) {
            Log.e(TAG, "completeArchive error: ${e.message}", e)
            ArchiveStatusResult.NetworkError(e)
        }
    }

    private fun archiveApiError(response: Response<*>): ArchiveStatusResult.ApiError {
        val raw = response.errorBody()?.string()
        val parsed = raw?.let { runCatching { Gson().fromJson(it, AuthErrorBody::class.java) }.getOrNull() }
        return ArchiveStatusResult.ApiError(response.code(), parsed?.code, parsed?.message)
    }
}
