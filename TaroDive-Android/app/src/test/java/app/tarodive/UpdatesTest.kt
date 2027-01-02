package app.tarodive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatesTest {
    @Test fun readsTheVersionOfATag() {
        assertEquals("1.2.0", Updates.versionIn("v1.2.0"))
        assertNull(Updates.versionIn("Beta"))
    }

    @Test fun comparesVersionsByNumber() {
        assertTrue(Updates.isNewer("1.10.0", "1.9.0"))
        assertTrue(Updates.isNewer("1.3.0", "1.2.0"))
        assertFalse(Updates.isNewer("1.2.0", "1.2.0"))
        assertFalse(Updates.isNewer("1.1.0", "1.2.0"))
        assertFalse(Updates.isNewer(null, "1.2.0"))
    }
}
