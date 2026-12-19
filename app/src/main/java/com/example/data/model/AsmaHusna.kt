package com.example.data.model

import android.content.Context
import org.json.JSONArray

data class AsmaHusnaItem(
    val number: Int,
    val name: String
)

object AsmaHusnaRepository {

    private val DIACRITICS_REGEX = Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]")

    fun loadNames(context: Context): List<AsmaHusnaItem> {
        return runCatching {
            val jsonText = context.assets.open("asma_husna.json").bufferedReader(Charsets.UTF_8).use {
                it.readText()
            }
            val array = JSONArray(jsonText)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val name = array.optString(i).trim()
                    if (name.isNotEmpty()) {
                        add(AsmaHusnaItem(number = i + 1, name = name))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    /**
     * Normalize Arabic text for forgiving search:
     * removes diacritics/tatweel, normalizes alef forms, and ignores leading "ال".
     */
    fun normalizeForSearch(raw: String): String {
        val stripped = raw
            .replace(DIACRITICS_REGEX, "")
            .replace("أ", "ا")
            .replace("إ", "ا")
            .replace("آ", "ا")
            .replace("ٱ", "ا")
            .replace("ؤ", "و")
            .replace("ئ", "ي")
            .replace("ى", "ي")
            .trim()
        return stripped
            .split(Regex("\\s+"))
            .joinToString(" ") { word ->
                if (word.startsWith("ال") && word.length > 2) word.removePrefix("ال") else word
            }
    }

    fun matchesQuery(name: String, query: String): Boolean {
        val normQuery = normalizeForSearch(query)
        if (normQuery.isEmpty()) return true
        val normName = normalizeForSearch(name)
        val rawNoDiacritics = name.replace(DIACRITICS_REGEX, "")
            .replace("أ", "ا").replace("إ", "ا").replace("آ", "ا").replace("ٱ", "ا")
        val queryNoDiacritics = query.replace(DIACRITICS_REGEX, "")
            .replace("أ", "ا").replace("إ", "ا").replace("آ", "ا").replace("ٱ", "ا").trim()
        return normName.contains(normQuery, ignoreCase = true) ||
            rawNoDiacritics.contains(queryNoDiacritics, ignoreCase = true)
    }
}
