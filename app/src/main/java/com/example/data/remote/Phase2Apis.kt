package com.example.data.remote

import com.example.data.model.AladhanQiblaResponse
import com.example.data.model.AladhanTimingsResponse
import com.example.data.model.NominatimPlaceDto
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface AladhanApi {
    @GET("timings/{timestamp}")
    suspend fun getTimings(
        @Path("timestamp") timestampSeconds: Long,
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("method") method: Int
    ): AladhanTimingsResponse

    @GET("qibla/{latitude}/{longitude}")
    suspend fun getQibla(
        @Path("latitude") latitude: Double,
        @Path("longitude") longitude: Double
    ): AladhanQiblaResponse
}

interface NominatimApi {
    @GET("search")
    suspend fun searchCity(
        @Query("q") query: String,
        @Query("format") format: String = "jsonv2",
        @Query("limit") limit: Int = 8,
        @Query("accept-language") language: String = "ar"
    ): List<NominatimPlaceDto>
}
