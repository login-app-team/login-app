package com.example.login_team.common

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

object RecordRepository {

    private const val PREFS_NAME = "login_records"
    private val dateFmt = SimpleDateFormat("yyyy.MM.dd", Locale.getDefault())

    data class HighlightRecord(
        val contentTitle: String,
        val sceneName: String,
        val timeRange: String,
        val comment: String,
        val episode: String,
        val savedAt: String,
        val photoUri: String = ""
    )

    data class ReviewRecord(
        val contentTitle: String,
        val reviewText: String,
        val savedAt: String,
        val emotionIndex: Int = -1
    )

    data class EpisodeRecord(
        val contentTitle: String,
        val episode: String,
        val note: String,
        val savedAt: String,
        val emotionIndex: Int = -1
    )

    fun today(): String = dateFmt.format(Date())

    // ─── 명장면 ───
    fun saveHighlight(ctx: Context, r: HighlightRecord) {
        val key = "highlights_${r.contentTitle}"
        val arr = load(ctx, key)
        arr.put(JSONObject().apply {
            put("contentTitle", r.contentTitle)
            put("sceneName", r.sceneName)
            put("timeRange", r.timeRange)
            put("comment", r.comment)
            put("episode", r.episode)
            put("savedAt", r.savedAt)
            put("photoUri", r.photoUri)
        })
        prefs(ctx).edit().putString(key, arr.toString()).apply()
    }

    fun getHighlights(ctx: Context, contentTitle: String): List<HighlightRecord> =
        load(ctx, "highlights_$contentTitle").toList {
            HighlightRecord(
                getString("contentTitle"),
                getString("sceneName"),
                getString("timeRange"),
                getString("comment"),
                getString("episode"),
                getString("savedAt"),
                optString("photoUri", "")
            )
        }.reversed()

    fun updateHighlight(ctx: Context, original: HighlightRecord, updated: HighlightRecord) {
        val key = "highlights_${original.contentTitle}"
        val arr = load(ctx, key)
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            if (obj.getString("sceneName") == original.sceneName &&
                obj.getString("timeRange") == original.timeRange &&
                obj.getString("savedAt") == original.savedAt) {
                arr.put(i, JSONObject().apply {
                    put("contentTitle", updated.contentTitle)
                    put("sceneName", updated.sceneName)
                    put("timeRange", updated.timeRange)
                    put("comment", updated.comment)
                    put("episode", updated.episode)
                    put("savedAt", updated.savedAt)
                    put("photoUri", updated.photoUri)
                })
                break
            }
        }
        prefs(ctx).edit().putString(key, arr.toString()).apply()
    }

    // ─── 총평 ───
    fun saveReview(ctx: Context, r: ReviewRecord) {
        val key = "reviews_${r.contentTitle}"
        val arr = load(ctx, key)
        arr.put(JSONObject().apply {
            put("contentTitle", r.contentTitle)
            put("reviewText", r.reviewText)
            put("savedAt", r.savedAt)
            put("emotionIndex", r.emotionIndex)
        })
        prefs(ctx).edit().putString(key, arr.toString()).apply()
    }

    fun getReviews(ctx: Context, contentTitle: String): List<ReviewRecord> =
        load(ctx, "reviews_$contentTitle").toList {
            ReviewRecord(
                getString("contentTitle"),
                getString("reviewText"),
                getString("savedAt"),
                optInt("emotionIndex", -1)
            )
        }.reversed()

    fun updateReview(ctx: Context, original: ReviewRecord, updated: ReviewRecord) {
        val key = "reviews_${original.contentTitle}"
        val arr = load(ctx, key)
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            if (obj.getString("reviewText") == original.reviewText &&
                obj.getString("savedAt") == original.savedAt) {
                arr.put(i, JSONObject().apply {
                    put("contentTitle", updated.contentTitle)
                    put("reviewText", updated.reviewText)
                    put("savedAt", updated.savedAt)
                    put("emotionIndex", updated.emotionIndex)
                })
                break
            }
        }
        prefs(ctx).edit().putString(key, arr.toString()).apply()
    }

    // ─── 회차별 기록 ───
    fun saveEpisode(ctx: Context, r: EpisodeRecord) {
        val key = "episodes_${r.contentTitle}"
        val arr = load(ctx, key)
        arr.put(JSONObject().apply {
            put("contentTitle", r.contentTitle)
            put("episode", r.episode)
            put("note", r.note)
            put("savedAt", r.savedAt)
            put("emotionIndex", r.emotionIndex)
        })
        prefs(ctx).edit().putString(key, arr.toString()).apply()
    }

    fun getEpisodes(ctx: Context, contentTitle: String): List<EpisodeRecord> =
        load(ctx, "episodes_$contentTitle").toList {
            EpisodeRecord(
                getString("contentTitle"),
                getString("episode"),
                getString("note"),
                getString("savedAt"),
                optInt("emotionIndex", -1)
            )
        }.reversed()

    fun updateEpisode(ctx: Context, original: EpisodeRecord, updated: EpisodeRecord) {
        val key = "episodes_${original.contentTitle}"
        val arr = load(ctx, key)
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            if (obj.getString("episode") == original.episode &&
                obj.getString("savedAt") == original.savedAt) {
                arr.put(i, JSONObject().apply {
                    put("contentTitle", updated.contentTitle)
                    put("episode", updated.episode)
                    put("note", updated.note)
                    put("savedAt", updated.savedAt)
                    put("emotionIndex", updated.emotionIndex)
                })
                break
            }
        }
        prefs(ctx).edit().putString(key, arr.toString()).apply()
    }

    // ─── 내부 헬퍼 ───
    private fun prefs(ctx: Context) =
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun load(ctx: Context, key: String): JSONArray {
        val s = prefs(ctx).getString(key, null) ?: return JSONArray()
        return runCatching { JSONArray(s) }.getOrElse { JSONArray() }
    }

    private fun <T> JSONArray.toList(mapper: JSONObject.() -> T): List<T> =
        (0 until length()).map { getJSONObject(it).mapper() }
}
