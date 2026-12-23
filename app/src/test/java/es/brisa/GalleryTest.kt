package es.brisa

import org.junit.Assert.*
import org.junit.Test

class GalleryTest {
    private val day = 86400000L
    private val photo =
        Media(
            "content://media/1",
            "Pictures/Screenshots",
            "A.jpg",
            100_000_000,
            day,
            0,
            false,
            false,
            1,
        )

    @Test
    fun directions() {
        assertEquals(Choice.MARK, gesture(-100f, 20f, 76f))
        assertEquals(Choice.KEEP, gesture(90f, 10f, 76f))
        assertEquals(Choice.PROTECT, gesture(-80f, -150f, 76f))
    }

    @Test
    fun avoidAccidentalMarks() {
        assertNull(gesture(-70f, 0f, 76f))
        assertNull(gesture(-90f, 140f, 76f))
    }

    @Test
    fun oldScreenshotsOnly() {
        assertFalse(photo.capture(30, 31 * day))
        assertTrue(photo.capture(30, 32 * day))
        assertFalse(photo.copy(video = true).capture(30, 32 * day))
        assertFalse(photo.copy(folder = "Camera").capture(30, 32 * day))
    }

    @Test
    fun videoThreshold() {
        assertFalse(photo.bigVideo)
        assertTrue(photo.copy(video = true).bigVideo)
        assertFalse(photo.copy(video = true, bytes = 99_999_999).bigVideo)
    }

    @Test
    fun protection() {
        assertTrue(photo.eligible(null, emptySet(), true))
        assertFalse(photo.eligible(null, setOf(photo.folder), false))
        assertFalse(photo.copy(favorite = true).eligible(null, emptySet(), true))
        Choice.entries.forEach { assertFalse(photo.eligible(it, emptySet(), false)) }
    }

    @Test
    fun changedFileDoesNotInheritDecision() {
        assertNotEquals(photo.key, photo.copy(generation = 2).key)
    }
}
