package com.example.login_team.network

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {

    private const val DEFAULT_BASE_URL = "http://52.53.12.26:3000/api/"

    @Volatile
    private var baseUrl: String = DEFAULT_BASE_URL

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BODY
    }

    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(loggingInterceptor)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    @Volatile
    var service: ApiService = buildService()
        private set

    private fun buildService(): ApiService {
        val retrofit = Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
        return retrofit.create(ApiService::class.java)
    }

    // 테스트에서 MockWebServer 주소로 바꿔치기할 때만 사용한다. 운영 코드 경로는 그대로 DEFAULT_BASE_URL을 쓴다.
    fun setBaseUrlForTesting(url: String) {
        baseUrl = url
        service = buildService()
    }

    fun resetBaseUrlForTesting() {
        baseUrl = DEFAULT_BASE_URL
        service = buildService()
    }
}
