package app.atelier.womenscalculator.nativeapp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    @Test fun updateDateIsConvertedToTaipeiCalendarDate() {
        assertEquals("2026/12/10", formatRateUpdateDate("Wed, 09 Dec 2026 20:00:00 -0800"))
    }

    @Test fun invalidOrPartialUpdateDateIsNotInvented() {
        assertNull(formatRateUpdateDate("not-a-date"))
        assertNull(formatRateUpdateDate("Thu, 10 Dec 2026 00:00:00 +0000 trailing"))
        assertNull(formatRateUpdateDate("Tue, 31 Feb 2026 00:00:00 +0000"))
    }
}
