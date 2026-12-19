package com.example.data.repository

import android.util.Log
import com.example.data.model.CitySearchResult
import com.example.data.model.NearbyMosque
import com.example.data.model.PrayerKey
import com.example.data.model.PrayerSchedule
import com.example.data.model.PrayerTimeEntry
import com.example.data.remote.AladhanApi
import com.example.data.remote.NetworkModule
import com.example.data.remote.NominatimApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONException
import org.json.JSONObject
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.net.UnknownHostException
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class MosqueQueryResult(
    val mosques: List<NearbyMosque>,
    val radiusMetersUsed: Int,
    val serverUsed: String = "none",
    val httpStatusOrError: String = "none",
    val succeeded: Boolean = true
)

class PrayerMosqueRepository(
    private val aladhanApi: AladhanApi,
    private val nominatimApi: NominatimApi,
    private val okHttpClient: OkHttpClient
) {
    private val tag = "MihyayOverpass"

    private val overpassServers = listOf(
        "https://overpass-api.de/api/interpreter",
        "https://overpass.kumi.systems/api/interpreter",
        "https://overpass.private.coffee/api/interpreter"
    )

    suspend fun fetchPrayerSchedule(
        latitude: Double,
        longitude: Double,
        locationLabel: String,
        methodId: Int
    ): Result<PrayerSchedule> = withContext(Dispatchers.IO) {
        try {
            val timestampSeconds = System.currentTimeMillis() / 1000L
            val response = aladhanApi.getTimings(
                timestampSeconds = timestampSeconds,
                latitude = latitude,
                longitude = longitude,
                method = methodId
            )
            if (response.code != 200) {
                return@withContext Result.failure(
                    IllegalStateException("Aladhan returned code ${response.code}")
                )
            }
            val timingsMap = response.data.timings
            val keyToApiName = mapOf(
                PrayerKey.FAJR to "Fajr",
                PrayerKey.SUNRISE to "Sunrise",
                PrayerKey.DHUHR to "Dhuhr",
                PrayerKey.ASR to "Asr",
                PrayerKey.MAGHRIB to "Maghrib",
                PrayerKey.ISHA to "Isha"
            )
            val entries = PrayerKey.entries.mapNotNull { key ->
                val raw = timingsMap[keyToApiName[key]] ?: return@mapNotNull null
                val clean = raw.substringBefore(" ").trim()
                PrayerTimeEntry(key = key, time24 = clean)
            }
            val hijri = response.data.date.hijri
            val hijriReadable = "${hijri.day} ${hijri.month.ar} ${hijri.year} هـ"
            Result.success(
                PrayerSchedule(
                    locationLabel = locationLabel,
                    latitude = latitude,
                    longitude = longitude,
                    methodId = methodId,
                    dateReadable = response.data.date.readable,
                    hijriReadable = hijriReadable,
                    entries = entries
                )
            )
        } catch (e: Exception) {
            Log.w(tag, "Aladhan timings error: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun fetchQiblaBearing(
        latitude: Double,
        longitude: Double
    ): Result<Double> = withContext(Dispatchers.IO) {
        try {
            val resp = aladhanApi.getQibla(latitude, longitude)
            if (resp.code == 200) {
                Result.success(resp.data.direction)
            } else {
                Result.success(computeQiblaFallback(latitude, longitude))
            }
        } catch (e: Exception) {
            Log.w(tag, "Aladhan qibla error, using spherical fallback: ${e.message}")
            Result.success(computeQiblaFallback(latitude, longitude))
        }
    }

    fun computeQiblaFallback(latDeg: Double, lngDeg: Double): Double {
        val kaabaLat = Math.toRadians(21.422487)
        val kaabaLng = Math.toRadians(39.826206)
        val userLat = Math.toRadians(latDeg)
        val dLng = kaabaLng - Math.toRadians(lngDeg)
        val y = sin(dLng)
        val x = cos(userLat) * kotlin.math.tan(kaabaLat) - sin(userLat) * cos(dLng)
        val deg = Math.toDegrees(atan2(y, x))
        return (deg + 360.0) % 360.0
    }

    suspend fun searchCities(query: String): Result<List<CitySearchResult>> =
        withContext(Dispatchers.IO) {
            try {
                val results = nominatimApi.searchCity(
                    query = query.trim(),
                    format = "jsonv2"
                )
                Result.success(
                    results.mapNotNull { dto ->
                        val lat = dto.lat.toDoubleOrNull() ?: return@mapNotNull null
                        val lon = dto.lon.toDoubleOrNull() ?: return@mapNotNull null
                        val shortName = dto.name?.takeIf { it.isNotBlank() }
                            ?: dto.displayName.substringBefore(",").trim()
                        CitySearchResult(
                            displayName = dto.displayName,
                            shortName = shortName,
                            latitude = lat,
                            longitude = lon
                        )
                    }
                )
            } catch (e: Exception) {
                Log.w(tag, "Nominatim search error: ${e.message}")
                Result.failure(e)
            }
        }

    /**
     * Queries OpenStreetMap Overpass via POST application/x-www-form-urlencoded with "data=" + URL-encoded query.
     * Checks HTTP 200 and JSON prefix before parsing (never crashes on XML/HTML), retries once after 1.5 s
     * before trying the next fallback server, and expands radius 2000 -> 5000 -> 10000 m if < 5 results.
     */
    suspend fun fetchNearestMosques(
        latitude: Double,
        longitude: Double
    ): MosqueQueryResult = withContext(Dispatchers.IO) {
        val radii = listOf(2000, 5000, 10000)
        val formMediaType = "application/x-www-form-urlencoded; charset=utf-8".toMediaType()
        var lastServer = "none"
        var lastStatusOrError = "none"
        var lastRadius = radii.first()
        var bestResult: MosqueQueryResult? = null

        for (radius in radii) {
            lastRadius = radius
            val query = "[out:json][timeout:25];" +
                "(" +
                "node[\"amenity\"=\"place_of_worship\"][\"religion\"=\"muslim\"](around:$radius,$latitude,$longitude);" +
                "way[\"amenity\"=\"place_of_worship\"][\"religion\"=\"muslim\"](around:$radius,$latitude,$longitude);" +
                "relation[\"amenity\"=\"place_of_worship\"][\"religion\"=\"muslim\"](around:$radius,$latitude,$longitude);" +
                ");" +
                "out center tags;"
            val encodedBody = "data=" + URLEncoder.encode(query, "UTF-8")

            var radiusSuccess = false
            for (endpoint in overpassServers) {
                lastServer = endpoint
                var attemptSucceeded = false

                // Try up to 2 times per server with a 1.5 s retry delay before switching servers
                for (attempt in 1..2) {
                    try {
                        val request = Request.Builder()
                            .url(endpoint)
                            .header("User-Agent", NetworkModule.USER_AGENT)
                            .header("Accept", "application/json")
                            .post(encodedBody.toRequestBody(formMediaType))
                            .build()

                        val (httpCode, rawBody) = okHttpClient.newCall(request).execute().use { resp ->
                            resp.code to (resp.body?.string() ?: "")
                        }

                        if (httpCode != 200) {
                            lastStatusOrError = "HTTP $httpCode"
                            Log.w(tag, "Overpass $endpoint attempt $attempt returned HTTP $httpCode: ${rawBody.take(200)}")
                            throw IllegalStateException(lastStatusOrError)
                        }

                        val trimmed = rawBody.trimStart('\uFEFF', ' ', '\t', '\r', '\n')
                        if (trimmed.isEmpty() || (!trimmed.startsWith("{") && !trimmed.startsWith("["))) {
                            val snippet = trimmed.take(200)
                            lastStatusOrError = when {
                                trimmed.startsWith("<?xml", ignoreCase = true) -> "الخادم رجع XML"
                                trimmed.startsWith("<", ignoreCase = true) -> "الخادم رجع HTML"
                                else -> "استجابة غير صالحة (ليست JSON)"
                            }
                            Log.w(tag, "Overpass $endpoint attempt $attempt non-JSON ($lastStatusOrError): $snippet")
                            throw IllegalStateException(lastStatusOrError)
                        }

                        val parsed = parseOverpassMosques(trimmed, latitude, longitude)
                        lastStatusOrError = "HTTP 200"
                        bestResult = MosqueQueryResult(
                            mosques = parsed,
                            radiusMetersUsed = radius,
                            serverUsed = endpoint,
                            httpStatusOrError = lastStatusOrError,
                            succeeded = true
                        )
                        attemptSucceeded = true
                        radiusSuccess = true
                        break
                    } catch (e: SocketTimeoutException) {
                        lastStatusOrError = "انتهت مهلة الاتصال (Timeout)"
                        Log.w(tag, "Overpass $endpoint attempt $attempt timeout: ${e.message}")
                    } catch (e: UnknownHostException) {
                        lastStatusOrError = "لا يوجد اتصال بالإنترنت"
                        Log.w(tag, "Overpass $endpoint attempt $attempt no host: ${e.message}")
                    } catch (e: JSONException) {
                        lastStatusOrError = "خطأ في قراءة JSON"
                        Log.w(tag, "Overpass $endpoint attempt $attempt JSONException: ${e.message}")
                    } catch (e: Exception) {
                        val msg = e.message.orEmpty()
                        if (msg.isNotBlank() && (msg.startsWith("HTTP") || msg.startsWith("الخادم") || msg.startsWith("استجابة"))) {
                            lastStatusOrError = msg
                        } else {
                            lastStatusOrError = "${e.javaClass.simpleName}: ${msg.ifBlank { "unknown" }}"
                        }
                        Log.w(tag, "Overpass $endpoint attempt $attempt failed: $lastStatusOrError")
                    }

                    if (attempt == 1) {
                        delay(1500L)
                    }
                }

                if (attemptSucceeded) break
            }

            if (radiusSuccess && bestResult != null && bestResult.mosques.size >= 5) {
                return@withContext bestResult
            }
        }

        bestResult ?: MosqueQueryResult(
            mosques = emptyList(),
            radiusMetersUsed = lastRadius,
            serverUsed = lastServer,
            httpStatusOrError = lastStatusOrError,
            succeeded = false
        )
    }

    private fun parseOverpassMosques(
        jsonString: String,
        userLat: Double,
        userLng: Double
    ): List<NearbyMosque> {
        return try {
            val root = JSONObject(jsonString)
            val elements = root.optJSONArray("elements") ?: return emptyList()
            val seenKeys = mutableSetOf<String>()
            val results = mutableListOf<NearbyMosque>()

            for (i in 0 until elements.length()) {
                val el = elements.optJSONObject(i) ?: continue
                val id = el.optLong("id")
                val center = el.optJSONObject("center")
                val lat = when {
                    el.has("lat") -> el.optDouble("lat")
                    center != null && center.has("lat") -> center.optDouble("lat")
                    else -> continue
                }
                val lon = when {
                    el.has("lon") -> el.optDouble("lon")
                    center != null && center.has("lon") -> center.optDouble("lon")
                    else -> continue
                }
                if (lat.isNaN() || lon.isNaN()) continue

                val tags = el.optJSONObject("tags")
                val name = tags?.optString("name:ar")?.takeIf { it.isNotBlank() }
                    ?: tags?.optString("name")?.takeIf { it.isNotBlank() }
                    ?: "مسجد"
                val street = tags?.optString("addr:street")?.takeIf { it.isNotBlank() }
                val city = tags?.optString("addr:city")?.takeIf { it.isNotBlank() }
                val address = listOfNotNull(street, city).joinToString("، ").ifBlank { null }

                val dedupeKey = "$name:${"%.4f".format(lat)}:${"%.4f".format(lon)}"
                if (!seenKeys.add(dedupeKey)) continue

                results.add(
                    NearbyMosque(
                        id = id,
                        name = name,
                        latitude = lat,
                        longitude = lon,
                        distanceMeters = haversineMeters(userLat, userLng, lat, lon),
                        address = address
                    )
                )
            }

            results.sortedBy { it.distanceMeters }
        } catch (e: JSONException) {
            Log.w(tag, "Safe JSON catch while parsing Overpass response: ${e.message}")
            throw e
        }
    }

    private fun haversineMeters(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Double {
        val r = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * r * asin(sqrt(a))
    }
}
