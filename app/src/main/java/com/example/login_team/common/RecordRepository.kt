package com.example.login_team.common

import android.util.Log
import com.example.login_team.network.ApiClient
import com.example.login_team.network.EpisodeRecordCreateRequest
import com.example.login_team.network.EpisodeRecordUpdateRequest
import com.example.login_team.network.OverallReviewCreateRequest
import com.example.login_team.network.OverallReviewUpdateRequest
import com.example.login_team.network.RecordedContentDto
import com.example.login_team.network.SceneRecordCreateRequest
import com.example.login_team.network.SceneRecordUpdateRequest
import java.text.SimpleDateFormat
import java.util.*

// 명장면/총평/회차 기록을 서버 DB(RECORD_API_SPEC.md)와 통신해 저장/조회한다.
object RecordRepository {

    private const val TAG = "RecordRepository"
    private const val USER_ID = 1 // TODO: 로그인 붙으면 실제 로그인 사용자 ID로 교체

    private val dateFmt = SimpleDateFormat("yyyy.MM.dd", Locale.getDefault())
    private val isoFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.getDefault())

    // EmotionIcons.drawables 순서(0=excited,1=interested,2=angry,3=thinking,4=sad)를
    // 서버 emotionId(1=설레요,2=인상적이에요,3=흥미로워요,4=화나요,5=슬퍼요)로 매핑.
    // 아이콘 의미를 기준으로 한 추정 매핑이라 필요하면 조정할 것.
    private val EMOTION_IDS = listOf(1, 3, 4, 2, 5)

    private fun emotionIndexToId(index: Int): Int? = EMOTION_IDS.getOrNull(index)
    private fun emotionIdToIndex(id: Int): Int = EMOTION_IDS.indexOf(id)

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

    // "00:12 ~ 01:34" 중 시작 시간만 초 단위로 변환 (서버는 시작 시간 하나만 저장, 종료 시간 필드 없음)
    private fun startTimeToSeconds(timeRange: String): Int {
        val startPart = timeRange.split(Regex(" [~\\-] ")).firstOrNull() ?: return 0
        val parts = startPart.split(":")
        val min = parts.getOrNull(0)?.toIntOrNull() ?: 0
        val sec = parts.getOrNull(1)?.toIntOrNull() ?: 0
        return min * 60 + sec
    }

    // 서버는 시작 시간만 주므로 범위가 아닌 단일 "MM:SS" 표기로 재구성
    private fun sceneTimeToLabel(sceneTime: Int): String {
        val min = sceneTime / 60
        val sec = sceneTime % 60
        return "%02d:%02d".format(min, sec)
    }

    data class HighlightRecord(
        val id: Int = 0,
        val contentTitle: String,
        val sceneName: String,
        val timeRange: String,
        val comment: String,
        val episode: String,
        val savedAt: String,
        val photoUri: String = ""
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
            val response = ApiClient.service.createSceneRecord(
                contentId,
                SceneRecordCreateRequest(
                    userId = USER_ID,
                    episodeNumber = episodeLabelToNumber(r.episode),
                    sceneTitle = r.sceneName,
                    sceneTime = startTimeToSeconds(r.timeRange),
                    imageUrl = r.photoUri.ifBlank { null },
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
            val response = ApiClient.service.getSceneRecords(contentId, userId = USER_ID)
            if (!response.isSuccessful) return emptyList()
            response.body()?.sceneRecords.orEmpty().map { dto ->
                HighlightRecord(
                    id = dto.sceneRecordId,
                    contentTitle = contentTitle,
                    sceneName = dto.sceneTitle,
                    timeRange = sceneTimeToLabel(dto.sceneTime),
                    comment = dto.oneLineReview ?: "",
                    episode = episodeNumberToLabel(dto.episodeNumber),
                    savedAt = formatSavedAt(dto.createdAt),
                    photoUri = dto.imageUrl ?: ""
                )
            }.reversed()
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
                    imageUrl = updated.photoUri.ifBlank { null },
                    oneLineReview = updated.comment.ifBlank { null }
                )
            )
            response.isSuccessful
        } catch (e: Exception) {
            Log.e(TAG, "updateHighlight error: ${e.message}", e)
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
                    userId = USER_ID,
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
            val response = ApiClient.service.getOverallReviews(contentId, userId = USER_ID)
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

    suspend fun updateReview(overallReviewId: Int, updated: ReviewRecord): Boolean {
        return try {
            val emotionId = emotionIndexToId(updated.emotionIndex)
            val response = ApiClient.service.updateOverallReview(
                overallReviewId,
                OverallReviewUpdateRequest(
                    reviewText = updated.reviewText,
                    emotionIds = if (emotionId != null) listOf(emotionId) else emptyList()
                )
            )
            response.isSuccessful
        } catch (e: Exception) {
            Log.e(TAG, "updateReview error: ${e.message}", e)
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
                    userId = USER_ID,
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
            val response = ApiClient.service.getEpisodeRecords(contentId, userId = USER_ID)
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

    // ─── 아카이빙: 기록이 있는 콘텐츠 목록 ───
    // 주의: 서버에 watch_status(보는 중/다 봄) 조회 API가 없어서(PUT만 존재) "기록 중"과
    // "기록 완료"를 구분할 방법이 없다. 그래서 기록이 하나라도 있는 콘텐츠는 전부 "기록 완료"로 취급한다.
    suspend fun getRecordedContents(): List<RecordedContentDto> {
        return try {
            val response = ApiClient.service.getRecordedContents(userId = USER_ID, size = 100)
            if (!response.isSuccessful) return emptyList()
            response.body()?.contents.orEmpty()
        } catch (e: Exception) {
            Log.e(TAG, "getRecordedContents error: ${e.message}", e)
            emptyList()
        }
    }
}
