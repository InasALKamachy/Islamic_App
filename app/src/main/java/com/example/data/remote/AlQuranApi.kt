package com.example.data.remote

import com.example.data.model.SurahDetailResponse
import retrofit2.http.GET
import retrofit2.http.Path

interface AlQuranApi {
    @GET("surah/{surahNumber}/quran-uthmani")
    suspend fun getSurahUthmani(
        @Path("surahNumber") surahNumber: Int
    ): SurahDetailResponse
}
