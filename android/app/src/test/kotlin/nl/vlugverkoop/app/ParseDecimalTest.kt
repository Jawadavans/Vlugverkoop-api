package nl.vlugverkoop.app

import nl.vlugverkoop.app.ui.common.parseDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ParseDecimalTest {

    @Test
    fun `three digits after a dot or comma are thousands`() {
        assertEquals(18_750.0, parseDecimal("18.750")!!, 0.0)
        assertEquals(18_750.0, parseDecimal("18,750")!!, 0.0)
        assertEquals(1_250_000.0, parseDecimal("1.250.000")!!, 0.0)
    }

    @Test
    fun `one or two digits after it are cents`() {
        assertEquals(18_750.50, parseDecimal("18750,50")!!, 0.0)
        assertEquals(18_750.50, parseDecimal("18750.50")!!, 0.0)
        assertEquals(18_750.50, parseDecimal("18.750,50")!!, 0.0)
        assertEquals(1_250.5, parseDecimal("1,250.5")!!, 0.0)
    }

    @Test
    fun `anything else is not an amount`() {
        listOf("", "abc", "Infinity", "NaN", "-5", "1e5", "12.3456", "1.250,500", "1.2.3").forEach {
            assertNull(it, parseDecimal(it))
        }
    }
}
