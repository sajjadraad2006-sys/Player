package dev.auralis.studio.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RuntimeDiagnosticsLogTest {

    @Test
    fun redactSecrets_stripsApiKeysTokensAndQueryStrings() {
        val raw = "Failed AIzaSyD1234567890abcdefghijklmno url=https://rr1.googlevideo.com/videoplayback?expire=999&sig=secret123 token=abc"
        val safe = RuntimeDiagnosticsLog.redactSecrets(raw)
        assertFalse(safe.contains("AIzaSyD1234567890"))
        assertFalse(safe.contains("secret123"))
        assertFalse(safe.contains("expire=999"))
        assertTrue(safe.contains("?<redacted>"))
        assertTrue(safe.contains("<redacted-key>"))
    }

    @Test
    fun ringBuffer_capsAt60EntriesAndClearEmpties() {
        RuntimeDiagnosticsLog.clear()
        repeat(75) { idx ->
            RuntimeDiagnosticsLog.info("Test", "Entry $idx")
        }
        val snap = RuntimeDiagnosticsLog.snapshot()
        assertEquals(60, snap.size)
        assertTrue(snap.first().contains("Entry 74"))
        assertFalse(snap.any { it.contains("Entry 0]") })
        RuntimeDiagnosticsLog.clear()
        assertTrue(RuntimeDiagnosticsLog.snapshot().isEmpty())
    }
}
