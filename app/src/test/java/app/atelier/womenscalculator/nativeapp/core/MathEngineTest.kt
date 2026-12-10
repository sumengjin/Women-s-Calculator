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
        assertEquals(6.0, MathEngine.evaluate("(2)(3)"), 0.0)
        assertEquals(6.0, MathEngine.evaluate("2√(9)"), 0.0)
    }

    @Test fun piIsAValueAndSupportsImplicitMultiplication() {
        assertEquals(Math.PI, MathEngine.evaluate("π"), 1e-11)
        assertEquals(Math.PI * 2.0, MathEngine.evaluate("2π"), 1e-11)
        assertEquals(Math.PI * 2.0, MathEngine.evaluate("π2"), 1e-11)
        assertEquals(Math.PI * Math.PI, MathEngine.evaluate("ππ"), 1e-10)
    }

    @Test fun signToggleExpressionsRemainValid() {
        assertEquals(-1.5, MathEngine.evaluate("−(1.5)"), 0.0)
        assertEquals(1.5, MathEngine.evaluate("−(−1.5)"), 0.0)
    }

    @Test fun squareAndReciprocalExpressions() {
        assertEquals(81.0, MathEngine.evaluate("(9)^2"), 0.0)
        assertEquals(0.25, MathEngine.evaluate("1÷(4)"), 0.0)
        assertEquals(-0.5, MathEngine.evaluate("1÷(−2)"), 0.0)
    }
    @Test fun scientificTokens() {
        assertEquals(9.0, MathEngine.evaluate("√(81)"), 0.0)
        assertEquals(9.0, MathEngine.evaluate("3^2"), 0.0)
    }

    @Test fun formattingAndErrors() {
        assertEquals("1,234.5", MathEngine.format(1234.5))
        assertThrows(IllegalArgumentException::class.java) { MathEngine.evaluate("1÷0") }
        assertThrows(IllegalArgumentException::class.java) { MathEngine.evaluate("√(−1)") }
    }

    @Test fun compoundScientificAndPercentExpressions() {
        assertEquals(100.0, MathEngine.evaluate("50%×200"), 0.0)
        assertEquals(8.0, MathEngine.evaluate("√(16)×2"), 0.0)
        assertEquals(15.0, MathEngine.evaluate("1+2(3+4)"), 0.0)
        assertEquals(0.25, MathEngine.evaluate("2^(−2)"), 0.0)
        assertEquals(0.25, MathEngine.evaluate("2^−2"), 0.0)
    }

    @Test fun precisionAndScientificFormattingMatchLegacy() {
        assertEquals(0.3, MathEngine.evaluate("0.1+0.2"), 0.0)
        assertEquals("1e+12", MathEngine.format(1.0e12))
        assertEquals("1e-10", MathEngine.format(1.0e-10))
        assertEquals("0", MathEngine.format(1.0e-15))
    }

    @Test fun scientificNotationCanBeParsedAndUsedInFurtherCalculations() {
        assertEquals(1.0e12, MathEngine.evaluate("1e+12"), 0.0)
        assertEquals(1.0e-10, MathEngine.evaluate("1E-10"), 0.0)
        assertEquals(1.0e12, MathEngine.evaluate("1e+12+1"), 0.0)
        assertEquals(1.0, MathEngine.evaluate("1e-10×1e10"), 0.0)
        assertThrows(IllegalArgumentException::class.java) { MathEngine.evaluate("1e+") }
    }
    @Test fun malformedAndOverflowingScientificLiteralsAreRejected() {
        assertThrows(IllegalArgumentException::class.java) { MathEngine.evaluate("1e2.3") }
        assertThrows(IllegalArgumentException::class.java) { MathEngine.evaluate("1e9999") }
        assertThrows(IllegalArgumentException::class.java) { MathEngine.evaluate("1e+") }
    }

    @Test fun scientificNotationContinuesThroughNormalOperators() {
        assertEquals(2.0e12, MathEngine.evaluate("1e+12×2"), 0.0)
        assertEquals(1.0, MathEngine.evaluate("1e-10×1e10"), 0.0)
    }

    @Test fun malformedExpressionsDoNotReturnPartialResults() {
        assertThrows(IllegalArgumentException::class.java) { MathEngine.evaluate("2+") }
        assertThrows(IllegalArgumentException::class.java) { MathEngine.evaluate("(2+3") }
        assertThrows(IllegalArgumentException::class.java) { MathEngine.evaluate("2..3") }
    }

}
