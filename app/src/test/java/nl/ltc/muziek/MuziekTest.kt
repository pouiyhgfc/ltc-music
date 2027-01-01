package nl.ltc.muziek

import nl.ltc.deel.magMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MuziekTest {
    @Test fun `de rij gaat verder waar hij was`() {
        assertEquals(Triple(listOf(1, 2, 3), 1, 500L), herstelRij(listOf(1, 2, 3), 1, 500) { true })
        // een nummer ervoor is weg: de plek schuift mee
        assertEquals(Triple(listOf(2, 3), 0, 500L), herstelRij(listOf(1, 2, 3), 1, 500) { it != 1 })
        // het nummer zelf is weg: het volgende begint vooraan
        assertEquals(Triple(listOf(1, 3), 1, 0L), herstelRij(listOf(1, 2, 3), 1, 500) { it != 2 })
        // het was het laatste
        assertEquals(Triple(listOf(1, 2), 1, 0L), herstelRij(listOf(1, 2, 3), 2, 500) { it != 3 })
        assertEquals(Triple(emptyList<Int>(), 0, 0L), herstelRij(listOf(1, 2), 1, 500) { false })
        assertEquals(Triple(emptyList<Int>(), 0, 0L), herstelRij(emptyList<Int>(), 0, 0) { true })
    }

    @Test fun `favorieten van versie 1 verhuizen mee`() {
        assertEquals(mapOf("Hardlopen" to listOf("c"), FAVORIETEN to listOf("b", "a")), metNieuweNaam(mapOf("Favorieten" to listOf("a", "b"), "Hardlopen" to listOf("c"), FAVORIETEN to listOf("b"))))
        assertEquals(mapOf("x" to listOf("a")), metNieuweNaam(mapOf("x" to listOf("a"))))
    }

    @Test fun `opnames en whatsapp doen niet mee`() {
        assertTrue(magMap("Music/", STANDAARD_MAPPEN))
        assertTrue(magMap("Download/", STANDAARD_MAPPEN))
        assertFalse(magMap("Recordings/Voice/", STANDAARD_MAPPEN))
        assertFalse(magMap("Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Audio/", STANDAARD_MAPPEN))
    }
}
