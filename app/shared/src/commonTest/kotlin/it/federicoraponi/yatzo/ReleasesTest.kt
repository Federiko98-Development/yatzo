package it.federicoraponi.yatzo

import it.federicoraponi.yatzo.net.isNewer
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReleasesTest {
    @Test
    fun comparesNumbersAndNotText() {
        assertTrue(isNewer("1.0.10", "1.0.9"))
        assertTrue(isNewer("1.1.0", "1.0.9"))
        assertTrue(isNewer("2.0", "1.9.9"))
        assertFalse(isNewer("1.0.4", "1.0.4"))
        assertFalse(isNewer("1.0.3", "1.0.4"))
        assertFalse(isNewer("1.9.9", "2.0.0"))
    }
}
