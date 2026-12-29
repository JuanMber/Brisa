package es.brisa

import java.io.ByteArrayOutputStream
import org.junit.Assert.*
import org.junit.Test

class UpdatePolicyTest {
    @Test
    fun foregroundChecks() {
        assertFalse(shouldCheck(0))
        assertFalse(shouldCheck(59_999))
        assertTrue(shouldCheck(60_000))
        assertTrue(shouldCheck(-1))
        assertTrue(shouldCheck(CHECK_INTERVAL_MS))
        assertEquals(300_000L, CHECK_INTERVAL_MS)
    }

    private val current = InstalledApk("es.brisa.personal", 3, "0.1.2", setOf("cert"))
    private val next = current.copy(code = 4, name = "0.1.3")

    @Test
    fun compatible() {
        validateUpdate(current, next, "0.1.3")
    }

    @Test
    fun rejectsDifferentApps() {
        assertThrows(UpdateProblem::class.java) {
            validateUpdate(current, next.copy(id = "es.brisa"))
        }
    }

    @Test
    fun requiresSameSigner() {
        for (certs in listOf(emptySet(), setOf("another"), setOf("cert", "another"))) {
            assertThrows(UpdateProblem::class.java) {
                validateUpdate(current, next.copy(certificates = certs))
            }
        }
    }

    @Test
    fun rejectsOldOrUnexpectedBuild() {
        assertThrows(UpdateProblem::class.java) { validateUpdate(next, current) }
        assertThrows(UpdateProblem::class.java) { validateUpdate(current, current) }
        assertThrows(UpdateProblem::class.java) { validateUpdate(current, next, "0.1.4") }
    }

    @Test
    fun comparesNumericVersions() {
        assertEquals("0.1.10", newerRelease("v0.1.10", "0.1.9"))
        assertNull(newerRelease("v0.1.3", "0.1.3"))
        assertNull(newerRelease("v0.1.9", "0.2.0"))
        assertThrows(UpdateProblem::class.java) { newerRelease("v../private", "0.1.3") }
    }

    @Test
    fun rejectsEmptyDownload() {
        assertThrows(UpdateProblem::class.java) {
            copyApk(byteArrayOf().inputStream(), ByteArrayOutputStream()) {}
        }
    }
}
