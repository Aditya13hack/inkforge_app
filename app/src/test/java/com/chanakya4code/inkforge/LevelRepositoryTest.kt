package com.chanakya4code.inkforge

import com.chanakya4code.inkforge.core.LevelRepository
import com.chanakya4code.inkforge.game.SampleLevels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LevelRepositoryTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun savesListsNewestFirstLoadsAndDeletesLevels() {
        val repo = LevelRepository(tempFolder.root)
        val older = SampleLevels.demoLevel1().copy(
            id = "lvl-old",
            createdAtMs = 1_000L,
            missionTitle = "Old Run",
        )
        val newer = SampleLevels.demoLevel2().copy(
            id = "lvl-new",
            createdAtMs = 5_000L,
            missionTitle = "New Run",
        )

        repo.saveBlueprintOnly(older)
        repo.saveBlueprintOnly(newer)

        val list = repo.list()
        assertEquals(2, list.size)
        assertEquals("lvl-new", list[0].id)
        assertEquals("New Run", list[0].title)
        assertEquals("lvl-old", list[1].id)

        val loaded = repo.loadBlueprint("lvl-new")
        assertNotNull(loaded)
        assertEquals("New Run", loaded?.missionTitle)
        assertEquals(newer.wallRects.size, loaded?.wallRects?.size)

        assertTrue(repo.delete("lvl-new"))
        assertFalse(repo.delete("lvl-new"))
        assertNull(repo.loadBlueprint("lvl-new"))
        assertEquals(listOf("lvl-old"), repo.list().map { it.id })
    }
}
