package app.openchart.android.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeframeParserTest {
    @Test
    fun canonicalizesMinutesAndMonthsLikeRustCore() {
        assertEquals("1h", TimeframeParser.parse("60m").getOrThrow())
        assertEquals("2h", TimeframeParser.parse("120").getOrThrow())
        assertEquals("22m", TimeframeParser.parseCustom("22", "m").getOrThrow())
        assertEquals("1Y", TimeframeParser.parse("12M").getOrThrow())
        assertEquals("10s", TimeframeParser.parseCustom("10", "s").getOrThrow())
        assertEquals("3D", TimeframeParser.parseCustom("3", "d").getOrThrow())
        assertEquals("2W", TimeframeParser.parse("2w").getOrThrow())
    }

    @Test
    fun rejectsInvalidAndOutOfRangeValues() {
        assertTrue(TimeframeParser.parse("0m").isFailure)
        assertTrue(TimeframeParser.parse("60s").isFailure)
        assertTrue(TimeframeParser.parse("25h").isFailure)
        assertTrue(TimeframeParser.parse("1441m").isFailure)
        assertTrue(TimeframeParser.parse("2Y").isFailure)
        assertTrue(TimeframeParser.parse("abc").isFailure)
        assertTrue(TimeframeParser.parseCustom("", "m").isFailure)
    }

    @Test
    fun speedsUpBridgePollingForSubminuteTimeframes() {
        assertTrue(TimeframeParser.isSubminute("1s"))
        assertTrue(TimeframeParser.isSubminute("30s"))
        assertFalse(TimeframeParser.isSubminute("1m"))
        assertEquals(200L, TimeframeParser.pollIntervalMs("1s"))
        assertEquals(650L, TimeframeParser.pollIntervalMs("4h"))
    }
}

