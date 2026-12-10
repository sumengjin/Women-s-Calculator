package app.atelier.womenscalculator.nativeapp.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExchangeRateRepositoryTest {
    private val ttl = 6 * 60 * 60 * 1000L

    @Test fun cacheRemainsFreshBeforeExpiry() {
        assertTrue(isRateCacheFresh(1_000L, 1_000L + ttl - 1L, ttl))
    }

    @Test fun cacheExpiresAtExactTtlBoundary() {
        assertFalse(isRateCacheFresh(1_000L, 1_000L + ttl, ttl))
    }

    @Test fun futureTimestampIsNotTreatedAsFresh() {
        assertFalse(isRateCacheFresh(2_000L, 1_000L, ttl))
    }

    @Test fun missingTimestampAndInvalidTtlAreNotFresh() {
        assertFalse(isRateCacheFresh(0L, 1_000L, ttl))
        assertFalse(isRateCacheFresh(1_000L, 1_001L, 0L))
    }
}
