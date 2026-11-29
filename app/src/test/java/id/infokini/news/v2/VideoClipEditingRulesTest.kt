package id.infokini.news.v2

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoClipEditingRulesTest {
    @Test fun acceptsValidOpenEndedAndBoundedRanges() {
        assertTrue(isValidVideoClipRange(0L, 0L, 120_000L))
        assertTrue(isValidVideoClipRange(5L, 15L, 120_000L))
        assertTrue(isValidVideoClipRange(120L, 0L, 120_500L))
        assertTrue(isValidVideoClipRange(0L, 0L, 0L))
    }

    @Test fun rejectsInvalidOrOutOfBoundsRanges() {
        assertFalse(isValidVideoClipRange(-1L, 0L, 120_000L))
        assertFalse(isValidVideoClipRange(8L, 8L, 120_000L))
        assertFalse(isValidVideoClipRange(9L, 8L, 120_000L))
        assertFalse(isValidVideoClipRange(120L, 0L, 120_000L))
        assertFalse(isValidVideoClipRange(5L, 121L, 120_000L))
    }

    @Test fun splitMustCreateTwoNonEmptySegments() {
        assertTrue(isValidVideoSplit(0L, 20L, 10L))
        assertFalse(isValidVideoSplit(0L, 20L, 0L))
        assertFalse(isValidVideoSplit(0L, 20L, 20L))
        assertFalse(isValidVideoSplit(5L, 5L, 6L))
        assertFalse(isValidVideoSplit(8L, 20L, 7L))
    }
}
