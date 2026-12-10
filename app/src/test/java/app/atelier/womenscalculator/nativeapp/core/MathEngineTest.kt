package app.atelier.womenscalculator.nativeapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class MathEngineTest {
    @Test fun arithmeticAndPrecedence() {
        assertEquals(14.0, MathEngine.evaluate("2+3×4"), 0.0)
        assertEquals(20.0, MathEngine.evaluate("(2+3)×4"), 0.0)
        assertEquals(512.0, MathEngine.evaluate("2^3^2"), 0.0)
    }

    @Test fun unaryPercentAndImplicitMultiplication() {
        assertEquals(-3.0, MathEngine.evaluate("−3"), 0.0)
        assertEquals(0.25, MathEngine.evaluate("25%"), 0.0)
        assertEquals(6.0, MathEngine.evaluate("2(3)"), 0.0)
        assertEquals(10.0, MathEngine.evaluate("5√(4)"), 0.0)
    }

    @Test fun scientificTokens() {
        assertEquals(9.0, MathEngine.evaluate("√(81)"), 0.0)
        assertEquals(9.0, MathEngine.evaluate("3^2"), 0.0)
        assertEquals(Math.PI, MathEngine.evaluate("π"), 1e-11)
    }

    @Test fun formattingAndErrors() {
        assertEquals("1,234.5", MathEngine.format(1234.5))
        assertThrows(IllegalArgumentException::class.java) { MathEngine.evaluate("1÷0") }
        assertThrows(IllegalArgumentException::class.java) { MathEngine.evaluate("√(−1)") }
    }
}
