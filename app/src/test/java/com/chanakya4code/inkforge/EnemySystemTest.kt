package com.chanakya4code.inkforge

import com.chanakya4code.inkforge.game.EnemyActor
import com.chanakya4code.inkforge.game.EnemySystem
import com.chanakya4code.inkforge.game.RayHit
import com.chanakya4code.inkforge.game.WallRaycaster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EnemySystemTest {
    @Test
    fun enemyReversesAtLedge() {
        val system = EnemySystem()
        system.enemies.add(EnemyActor(x = 5f, y = 1.3f, dir = 1, speed = 2f))
        val raycaster = WallRaycaster { x1, y1, x2, y2 ->
            // Floor exists only for x <= 5.2, no vertical walls.
            if (y2 < y1 && x1 <= 5.2f) RayHit(x1, 1f, 0.5f) else null
        }
        system.step(0.05f, raycaster, 1f, 1.3f, 0.32f, 0f, 14f, 1, false)
        assertEquals(-1, system.enemies[0].dir)
    }

    @Test
    fun enemyReversesAtWall() {
        val system = EnemySystem()
        system.enemies.add(EnemyActor(x = 5f, y = 1.3f, dir = 1, speed = 2f))
        val raycaster = WallRaycaster { x1, y1, x2, y2 ->
            when {
                y2 < y1 -> RayHit(x1, 1f, 0.5f) // infinite ground
                x2 > x1 -> RayHit(5.25f, y1, 0.5f) // wall right in front
                else -> null
            }
        }
        system.step(0.05f, raycaster, 1f, 1.3f, 0.32f, 0f, 14f, 1, false)
        assertEquals(-1, system.enemies[0].dir)
    }

    @Test
    fun stompKillsEnemyAndBouncesHero() {
        val system = EnemySystem()
        system.enemies.add(EnemyActor(x = 5f, y = 1.3f, dir = 1, speed = 0f))
        val groundOnly = WallRaycaster { x1, y1, _, y2 -> if (y2 < y1) RayHit(x1, 1f, 0.5f) else null }

        val out = system.step(0.01f, groundOnly, 5f, 1.65f, 0.32f, -3f, 14f, 1, false)
        assertFalse(system.enemies[0].alive)
        assertFalse(out.hitHero)
        assertNotNull(out.bounceVy)
        assertTrue(out.bounceVy!! > 0f)
    }

    @Test
    fun sideContactKillsHero() {
        val system = EnemySystem()
        system.enemies.add(EnemyActor(x = 5f, y = 1.3f, dir = 1, speed = 0f))
        val groundOnly = WallRaycaster { x1, y1, _, y2 -> if (y2 < y1) RayHit(x1, 1f, 0.5f) else null }

        val out = system.step(0.01f, groundOnly, 5.3f, 1.3f, 0.32f, 0f, 14f, 1, false)
        assertTrue(system.enemies[0].alive)
        assertTrue(out.hitHero)
    }
}
