package com.chanakya4code.inkforge

import com.chanakya4code.inkforge.core.ProceduralWav
import com.chanakya4code.inkforge.core.SfxEvent
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundWavBuilderTest {
    @Test
    fun allProceduralSfxEventsEmitValidRiffWaveHeaders() {
        for (event in SfxEvent.entries) {
            val wav = ProceduralWav.generate(event)
            assertTrue("$event wav too short: ${wav.size}", wav.size > 44)
            assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
            assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
            assertEquals("fmt ", String(wav, 12, 4, Charsets.US_ASCII))
            assertEquals("data", String(wav, 36, 4, Charsets.US_ASCII))

            val header = ByteBuffer.wrap(wav, 0, 44).order(ByteOrder.LITTLE_ENDIAN)
            assertEquals(wav.size - 8, header.getInt(4))
            assertEquals(16, header.getInt(16))
            assertEquals(1.toShort(), header.getShort(20))
            assertEquals(1.toShort(), header.getShort(22))
            assertEquals(ProceduralWav.SAMPLE_RATE_HZ, header.getInt(24))
            assertEquals(16.toShort(), header.getShort(34))
            assertEquals(wav.size - 44, header.getInt(40))
        }
    }
}
