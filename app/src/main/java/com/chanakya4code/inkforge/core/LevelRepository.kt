package com.chanakya4code.inkforge.core

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.chanakya4code.inkforge.domain.LevelBlueprint
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Metadata entry shown in the My Levels list screen (Part F6). */
data class SavedLevelSummary(
    val id: String,
    val title: String,
    val createdAtMs: Long,
    val rulesCount: Int,
    val coinCount: Int,
    val thumbFile: File?,
)

/** Loaded saved level bundle ready to launch in GameEngine. */
data class LoadedLevelBundle(
    val blueprint: LevelBlueprint,
    val heroSprite: Bitmap?,
)

/**
 * File-based persistence for My Levels (Part F6 / P2):
 * `rootDir/levels/<id>/{level.json, thumb.jpg, hero.png, source.jpg}`.
 */
class LevelRepository(private val rootDir: File) {
    private val levelsDir: File get() = File(rootDir, "levels")
    private val serializer = Json { prettyPrint = false; encodeDefaults = true; ignoreUnknownKeys = true }

    /** Saves blueprint JSON (pure JVM safe) plus optional bitmaps. */
    fun saveBlueprintOnly(blueprint: LevelBlueprint): File {
        val dir = File(levelsDir, blueprint.id).apply { mkdirs() }
        val jsonFile = File(dir, "level.json")
        jsonFile.writeText(serializer.encodeToString(blueprint))
        return jsonFile
    }

    /** Full save including thumbnail (<= 320 px), hero.png, and warped source.jpg (quality 85). */
    fun save(
        blueprint: LevelBlueprint,
        sourceWarped: Bitmap?,
        heroSprite: Bitmap?,
    ) {
        val dir = File(levelsDir, blueprint.id).apply { mkdirs() }
        saveBlueprintOnly(blueprint)

        sourceWarped?.takeIf { !it.isRecycled }?.let { bmp ->
            val srcFile = File(dir, "source.jpg")
            FileOutputStream(srcFile).use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
            val longSide = max(bmp.width, bmp.height)
            val scale = 320f / longSide.coerceAtLeast(1)
            val tw = (bmp.width * scale).roundToInt().coerceAtLeast(1)
            val th = (bmp.height * scale).roundToInt().coerceAtLeast(1)
            val thumb = Bitmap.createScaledBitmap(bmp, tw, th, true)
            try {
                FileOutputStream(File(dir, "thumb.jpg")).use { out ->
                    thumb.compress(Bitmap.CompressFormat.JPEG, 80, out)
                }
            } finally {
                if (thumb !== bmp) thumb.recycle()
            }
        }

        heroSprite?.takeIf { !it.isRecycled }?.let { bmp ->
            FileOutputStream(File(dir, "hero.png")).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
        }
    }

    /** Lists saved levels sorted by `createdAtMs` descending. */
    fun list(): List<SavedLevelSummary> {
        val dirs = levelsDir.listFiles()?.filter { it.isDirectory } ?: return emptyList()
        return dirs.mapNotNull { dir ->
            val jsonFile = File(dir, "level.json")
            if (!jsonFile.isFile) return@mapNotNull null
            runCatching {
                val bp = serializer.decodeFromString<LevelBlueprint>(jsonFile.readText())
                val thumb = File(dir, "thumb.jpg").takeIf { it.isFile }
                SavedLevelSummary(
                    id = bp.id,
                    title = bp.missionTitle,
                    createdAtMs = bp.createdAtMs,
                    rulesCount = bp.rules.size,
                    coinCount = bp.objects.count { it.type == com.chanakya4code.inkforge.domain.ObjectType.COIN },
                    thumbFile = thumb,
                )
            }.getOrNull()
        }.sortedByDescending { it.createdAtMs }
    }

    /** Loads a saved blueprint JSON (pure JVM safe). */
    fun loadBlueprint(id: String): LevelBlueprint? {
        val jsonFile = File(File(levelsDir, id), "level.json")
        if (!jsonFile.isFile) return null
        return runCatching { serializer.decodeFromString<LevelBlueprint>(jsonFile.readText()) }.getOrNull()
    }

    /** Loads a saved blueprint and optional hero sprite bitmap. */
    fun load(id: String): LoadedLevelBundle? {
        val bp = loadBlueprint(id) ?: return null
        val heroFile = File(File(levelsDir, id), "hero.png")
        val hero = if (heroFile.isFile) runCatching { BitmapFactory.decodeFile(heroFile.absolutePath) }.getOrNull() else null
        return LoadedLevelBundle(bp, hero)
    }

    /** Deletes a saved level directory recursively. */
    fun delete(id: String): Boolean {
        val dir = File(levelsDir, id)
        return if (dir.exists()) dir.deleteRecursively() else false
    }
}
