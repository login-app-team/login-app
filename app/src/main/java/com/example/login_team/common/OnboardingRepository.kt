package com.example.login_team.common

import android.util.Log
import com.example.login_team.network.ApiClient
import com.example.login_team.network.AuthErrorBody
import com.example.login_team.network.OnboardingOptions
import com.example.login_team.network.OnboardingPreferences
import com.example.login_team.network.OnboardingStateResponse
import com.google.gson.Gson
import retrofit2.Response

// GET/PUT /api/onboarding, GET /api/onboarding/options 연동.
object OnboardingRepository {

    private const val TAG = "OnboardingRepository"
    private val gson = Gson()

    sealed class Result<out T> {
        data class Success<out T>(val data: T) : Result<T>()
        data class ApiError(val httpCode: Int, val code: String?, val message: String?) : Result<Nothing>()
        data class NetworkError(val throwable: Throwable) : Result<Nothing>()
    }

    suspend fun getStatus(): Result<OnboardingStateResponse> {
        return try {
            val response = ApiClient.service.getOnboarding()
            val body = response.body()
            when {
                !response.isSuccessful -> apiError(response)
                body == null -> Result.ApiError(response.code(), null, "서버 응답 형식이 올바르지 않습니다")
                else -> Result.Success(body)
            }
        } catch (e: Exception) {
            Log.e(TAG, "getStatus error: ${e.message}", e)
            Result.NetworkError(e)
        }
    }

    // 5단계 화면들이 공유하는 OnboardingFlowState를 그대로 PUT한다.
    // 아직 다 채워지지 않았으면(예: 일부 필드가 비어 있음) 네트워크를 타지 않고 바로 에러를 돌려준다.
    suspend fun saveFlowState(): Result<OnboardingStateResponse> {
        val preferences = OnboardingFlowState.toPreferences()
            ?: return Result.ApiError(400, "INCOMPLETE_SELECTION", "아직 선택이 끝나지 않았습니다")
        return save(preferences)
    }

    suspend fun save(preferences: OnboardingPreferences): Result<OnboardingStateResponse> {
        return try {
            val response = ApiClient.service.putOnboarding(preferences)
            val body = response.body()
            when {
                !response.isSuccessful -> apiError(response)
                body == null -> Result.ApiError(response.code(), null, "서버 응답 형식이 올바르지 않습니다")
                else -> Result.Success(body)
            }
        } catch (e: Exception) {
            Log.e(TAG, "save error: ${e.message}", e)
            Result.NetworkError(e)
        }
    }

    // interestedContents는 첫 페이지(기본 size)만 가져온다. 검색·추가 페이지는 지금 화면에서 쓰지 않는다.
    suspend fun getOptions(contentQuery: String? = null): Result<OnboardingOptions> {
        return try {
            val response = ApiClient.service.getOnboardingOptions(contentQuery = contentQuery, size = 30)
            val body = response.body()
            when {
                !response.isSuccessful -> apiError(response)
                body == null -> Result.ApiError(response.code(), null, "서버 응답 형식이 올바르지 않습니다")
                else -> Result.Success(body.options)
            }
        } catch (e: Exception) {
            Log.e(TAG, "getOptions error: ${e.message}", e)
            Result.NetworkError(e)
        }
    }

    private fun apiError(response: Response<*>): Result.ApiError {
        val raw = response.errorBody()?.string()
        val parsed = raw?.let { runCatching { gson.fromJson(it, AuthErrorBody::class.java) }.getOrNull() }
        return Result.ApiError(response.code(), parsed?.code, parsed?.message)
    }
}
