package com.crunchai.data.hardware

import com.example.crunchai.domain.model.SoundType
import org.junit.Assert.assertEquals
import org.junit.Test

class YamnetScoreMapperTest {
    @Test
    fun mapsCrunchChewCoughSilenceFromYamnetIndices() {
        val crunch = scores(493 to 0.42f)
        assertEquals(SoundType.CHEW, YamnetScoreMapper.map(crunch).type)
        assertEquals("Хруст", YamnetScoreMapper.map(crunch).label)

        val chew = scores(49 to 0.40f)
        assertEquals("Чавканье", YamnetScoreMapper.map(chew).label)

        val cough = scores(42 to 0.51f, 494 to 0.05f)
        assertEquals(SoundType.COUGH, YamnetScoreMapper.map(cough).type)
        assertEquals("Кашель", YamnetScoreMapper.map(cough).label)

        val silence = scores(494 to 0.8f, 49 to 0.02f)
        assertEquals(SoundType.OTHER, YamnetScoreMapper.map(silence).type)
        assertEquals("Тишина", YamnetScoreMapper.map(silence).label)

        val purr = scores(77 to 0.55f, 70 to 0.2f)
        assertEquals(SoundType.PURR, YamnetScoreMapper.map(purr).type)
        assertEquals("Мурчание", YamnetScoreMapper.map(purr).label)

        val meow = scores(78 to 0.48f, 70 to 0.1f)
        assertEquals(SoundType.MEOW, YamnetScoreMapper.map(meow).type)
        assertEquals("Мяуканье", YamnetScoreMapper.map(meow).label)

        val bark = scores(70 to 0.6f, 77 to 0.1f, 78 to 0.1f)
        assertEquals(SoundType.BARK, YamnetScoreMapper.map(bark).type)
        assertEquals("Лай", YamnetScoreMapper.map(bark).label)
    }

    @Test
    fun clearTopClassClearsEventGate() {
        val cough = YamnetScoreMapper.map(scores(42 to 0.2f))
        assertEquals(SoundType.COUGH, cough.type)
        assert(cough.confidence >= 0.6f)
    }

    private fun scores(vararg peaks: Pair<Int, Float>): FloatArray {
        val values = FloatArray(521)
        peaks.forEach { (index, score) -> values[index] = score }
        return values
    }
}
