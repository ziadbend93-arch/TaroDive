package app.tarodive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** TaroDive does not look for updates on its own. */
class UpdatesTest {
    @Test fun updateDiscoveryIsOff() {
        assertEquals("", Updates.APK_URL)
        assertNull(Updates.versionIn("https://github.com/example/app/releases/tag/v9.0.0"))
        assertFalse(Updates.isNewer("9.0.0", "1.0.0"))
    }
}
