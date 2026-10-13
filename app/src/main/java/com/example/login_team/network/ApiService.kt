package com.example.login_team.network

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

interface ApiService {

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
}
