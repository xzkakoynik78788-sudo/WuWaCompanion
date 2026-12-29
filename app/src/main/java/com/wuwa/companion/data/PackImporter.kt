package com.wuwa.companion.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.InputStream
import java.util.zip.ZipInputStream

object PackImporter {
    suspend fun importBasePackIfEmpty(context: Context, db: CompanionDatabase): Int =
        withContext(Dispatchers.IO) {
            val existingRegions = db.dao().getRegions()
            if (existingRegions.isNotEmpty()) {
                return@withContext db.dao().getAllPoints().size
            }

            context.assets.open("packs/base_regions.json").use { input ->
                val jsonText = input.bufferedReader().readText()
                importJsonString(jsonText, db)
            }
        }

    suspend fun importFromUri(context: Context, uri: Uri, db: CompanionDatabase): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val contentResolver = context.contentResolver
                val mimeType = contentResolver.getType(uri).orEmpty()
                val rawName = uri.lastPathSegment.orEmpty().lowercase()

                val jsonText = contentResolver.openInputStream(uri)?.use { stream ->
                    if (mimeType.contains("zip") || rawName.endsWith(".zip")) {
                        extractJsonFromZip(stream)
                            ?: error("В архиве не найден JSON-файл пака")
                    } else {
                        stream.bufferedReader().readText()
                    }
                } ?: error("Не удалось открыть выбранный файл")

                importJsonString(jsonText, db)
            }
        }

    private fun extractJsonFromZip(inputStream: InputStream): String? {
        ZipInputStream(inputStream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && entry.name.endsWith(".json", ignoreCase = true)) {
                    return zip.bufferedReader().readText()
                }
                entry = zip.nextEntry
            }
        }
        return null
    }

    private suspend fun importJsonString(jsonText: String, db: CompanionDatabase): Int {
        val root = JSONObject(jsonText)
        val regionsArray = root.optJSONArray("regions") ?: return 0

        val collectedIds = db.dao().getAllPoints()
            .filter { it.isCollected }
            .map { it.id }
            .toSet()

        val regionEntities = mutableListOf<RegionEntity>()
        val pointEntities = mutableListOf<PointEntity>()

        for (i in 0 until regionsArray.length()) {
            val regionObj = regionsArray.optJSONObject(i) ?: continue
            val regionId = regionObj.optString("id").takeIf { it.isNotBlank() } ?: continue
            val regionName = regionObj.optString("name", regionId)
            val isStarter = regionObj.optBoolean("is_starter_friendly", false)

            regionEntities.add(
                RegionEntity(
                    id = regionId,
                    name = regionName,
                    isStarterFriendly = isStarter
                )
            )

            val pointsArray = regionObj.optJSONArray("points")
            if (pointsArray != null) {
                for (j in 0 until pointsArray.length()) {
                    val pointObj = pointsArray.optJSONObject(j) ?: continue
                    val pointId = pointObj.optString("id").takeIf { it.isNotBlank() } ?: continue

                    pointEntities.add(
                        PointEntity(
                            id = pointId,
                            regionId = regionId,
                            title = pointObj.optString("title", pointId),
                            category = pointObj.optString("category", "chest"),
                            astriteReward = pointObj.optInt("astrite_reward", 0),
                            x = pointObj.optDouble("x", 0.5).toFloat(),
                            y = pointObj.optDouble("y", 0.5).toFloat(),
                            requiresStory = pointObj.optBoolean("requires_story", false),
                            notes = pointObj.optString("notes", ""),
                            isCollected = pointId in collectedIds
                        )
                    )
                }
            }
        }

        db.dao().upsertRegions(regionEntities)
        db.dao().upsertPoints(pointEntities)
        return pointEntities.size
    }
}
