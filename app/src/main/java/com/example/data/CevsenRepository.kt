package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class CevsenRefrain(
    val arabic: String,
    val transliteration: String,
    val meaning: String
)

data class CevsenBabContent(
    val babNumber: Int,
    val arabic: List<String>,
    val transliteration: List<String>,
    val meaning: List<String>,
    val refrain: CevsenRefrain
)

data class CevsenClosingDua(
    val arabic: List<String>,
    val transliteration: List<String>,
    val meaning: List<String>
)

data class CevsenDataset(
    val babsByNumber: Map<Int, CevsenBabContent>,
    val closingDua: CevsenClosingDua
)

/**
 * Loads and caches the bundled 100 Bâbs of Cevşen-ül Kebir + the 100th-Bâb Closing Dua
 * from `assets/cevsen_babs.json`.
 */
object CevsenRepository {
    @Volatile
    private var cached: CevsenDataset? = null

    fun load(context: Context): CevsenDataset {
        cached?.let { return it }
        return synchronized(this) {
            cached?.let { return it }
            val jsonStr = context.applicationContext.assets
                .open("cevsen_babs.json")
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }

            val root = JSONObject(jsonStr)
            val babsArr = root.optJSONArray("babs") ?: JSONArray()
            val babsMap = LinkedHashMap<Int, CevsenBabContent>(100)
            for (i in 0 until babsArr.length()) {
                val obj = babsArr.optJSONObject(i) ?: continue
                val num = obj.optInt("babNumber", i + 1)
                val refrainObj = obj.optJSONObject("refrain")
                val refrain = CevsenRefrain(
                    arabic = refrainObj?.optString("arabic").orEmpty()
                        .ifBlank { ReadingPresetCatalog.CEVSEN_REFRAIN_ARABIC },
                    transliteration = refrainObj?.optString("transliteration").orEmpty()
                        .ifBlank { ReadingPresetCatalog.CEVSEN_REFRAIN_TR },
                    meaning = refrainObj?.optString("meaning").orEmpty()
                )
                babsMap[num] = CevsenBabContent(
                    babNumber = num,
                    arabic = obj.optJSONArray("arabic").toStringList(),
                    transliteration = obj.optJSONArray("transliteration").toStringList(),
                    meaning = obj.optJSONArray("meaning").toStringList(),
                    refrain = refrain
                )
            }

            val duaObj = root.optJSONObject("closingDua")
            val closingDua = CevsenClosingDua(
                arabic = duaObj?.optJSONArray("arabic").toStringList(),
                transliteration = duaObj?.optJSONArray("transliteration").toStringList(),
                meaning = duaObj?.optJSONArray("meaning").toStringList()
            )

            CevsenDataset(
                babsByNumber = babsMap,
                closingDua = closingDua
            ).also { cached = it }
        }
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return buildList(length()) {
            for (i in 0 until length()) {
                val s = optString(i).trim()
                if (s.isNotEmpty()) add(s)
            }
        }
    }
}
