package com.chanakya4code.inkforge

import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.domain.NRect
import com.chanakya4code.inkforge.vision.CandidateBox
import com.chanakya4code.inkforge.vision.SetOfMarkOverlay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SetOfMarkOverlayTest {
    @Test
    fun boxesAndIdPillsStayStrictlyInsideCanvasBounds() {
        val candidates = listOf(
            CandidateBox(1, 1, 0, 0, 40, 40, 20f, 20f, NRect(0.02f, 0.03f, 0.03f, 0.05f)),
            CandidateBox(2, 2, 1240, 680, 1279, 719, 1260f, 700f, NRect(0.98f, 0.97f, 0.03f, 0.05f)),
            CandidateBox(3, 3, 500, 300, 560, 360, 530f, 330f, NRect(0.41f, 0.45f, 0.05f, 0.08f)),
        )
        val layouts = SetOfMarkOverlay.computeLayout(candidates, Config.CANVAS_W, Config.CANVAS_H)
        assertEquals(listOf(1, 2, 3), layouts.map { it.id })
        for (l in layouts) {
            assertTrue(l.left in 0 until Config.CANVAS_W)
            assertTrue(l.right in 0 until Config.CANVAS_W)
            assertTrue(l.top in 0 until Config.CANVAS_H)
            assertTrue(l.bottom in 0 until Config.CANVAS_H)
            assertTrue(l.pillLeft >= 0 && l.pillRight <= Config.CANVAS_W)
            assertTrue(l.pillTop >= 0 && l.pillBottom <= Config.CANVAS_H)
        }
    }
}
