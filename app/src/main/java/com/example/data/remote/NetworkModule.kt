package com.example.data.remote

import android.util.Log
import com.squareup.moshi.Moshi
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit

object NetworkModule {
    const val USER_AGENT = "Mihyay-App/1.0"
    private const val TAG = "MihyayNetwork"

    private const val ALQURAN_BASE_URL = "https://api.alquran.cloud/v1/"
    private const val ALADHAN_BASE_URL = "https://api.aladhan.com/v1/"
    private const val NOMINATIM_BASE_URL = "https://nominatim.openstreetmap.org/"

    val moshi: Moshi by lazy {
        Moshi.Builder().build()
    }

    /**
     * Base client used by raw OkHttp callers (e.g. Overpass) that inspect
     * HTTP status and body text directly before parsing JSON.
     */
    val okHttpClient: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("Accept", "application/json")
                    .header("User-Agent", USER_AGENT)
                    .build()
                chain.proceed(req)
            }
            .addInterceptor(logging)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Retrofit client that guards against XML/HTML error payloads returned instead of JSON
     * so Moshi never throws an unhandled JSON parsing exception.
     */
    private val jsonGuardedClient: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .addInterceptor { chain ->
                val request = chain.request()
                val response = chain.proceed(request)
                if (response.code != 200) {
                    val snippet = runCatching { response.peekBody(200).string() }.getOrDefault("")
                    Log.w(TAG, "Non-200 HTTP ${response.code} from ${request.url}: ${snippet.take(200)}")
                    response.close()
                    throw IOException("HTTP ${response.code}")
                }
                val peek = runCatching { response.peekBody(512).string() }.getOrDefault("")
                val trimmed = peek.trimStart('\uFEFF', ' ', '\t', '\r', '\n')
                if (trimmed.isEmpty() || (!trimmed.startsWith("{") && !trimmed.startsWith("["))) {
                    val reason = when {
                        trimmed.startsWith("<?xml", ignoreCase = true) -> "الخادم رجع XML"
                        trimmed.startsWith("<", ignoreCase = true) -> "الخادم رجع HTML"
                        else -> "استجابة غير صالحة (ليست JSON)"
                    }
                    Log.w(TAG, "$reason from ${request.url}: ${trimmed.take(200)}")
                    response.close()
                    throw IOException(reason)
                }
                response
            }
            .build()
    }

    val alQuranApi: AlQuranApi by lazy {
        Retrofit.Builder()
            .baseUrl(ALQURAN_BASE_URL)
            .client(jsonGuardedClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(AlQuranApi::class.java)
    }

    val aladhanApi: AladhanApi by lazy {
        Retrofit.Builder()
            .baseUrl(ALADHAN_BASE_URL)
            .client(jsonGuardedClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(AladhanApi::class.java)
    }

    val nominatimApi: NominatimApi by lazy {
        Retrofit.Builder()
            .baseUrl(NOMINATIM_BASE_URL)
            .client(jsonGuardedClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(NominatimApi::class.java)
    }
}
