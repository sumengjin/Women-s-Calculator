package app.atelier.womenscalculator.nativeapp.core
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
class FeatureCalculationsTest {
 @Test fun currencyUsesUsdPivot() { val s=RateSnapshot(mapOf("USD" to 1.0,"JPY" to 150.0,"EUR" to .9),"today",1L,RateSource.LIVE); assertEquals(166.6666666667,ExchangeRateMath.convert(1.0,s,"EUR","JPY"),.0001) }
 @Test fun unsupportedCurrencyDoesNotSilentlyReturnOneToOne() {
  val s = RateSnapshot(mapOf("USD" to 1.0, "JPY" to 150.0), "today", 1L, RateSource.LIVE)
  org.junit.Assert.assertThrows(IllegalStateException::class.java) { ExchangeRateMath.rate(s, "USD", "XYZ") }
 }
 @Test fun currencyFormattingMatchesLegacyVariableDecimals() {
  assertEquals("100", CurrencyCatalog.formatAmount(100.0, "USD"))
  assertEquals("100.5", CurrencyCatalog.formatAmount(100.5, "USD"))
  assertEquals("1,234.56", CurrencyCatalog.formatAmount(1234.56, "USD"))
  assertEquals("100", CurrencyCatalog.formatAmount(100.4, "JPY"))
  assertEquals("0", CurrencyCatalog.formatAmount(Double.POSITIVE_INFINITY, "USD"))
 }
 @Test fun nonFiniteInputsCannotPoisonFinancialCalculations() {
  val snapshot = RateSnapshot(mapOf("USD" to 1.0, "JPY" to 150.0), "today", 1L, RateSource.LIVE)
  assertEquals(0.0, ExchangeRateMath.convert(Double.POSITIVE_INFINITY, snapshot, "USD", "JPY"), 0.0)
  assertEquals(0.0, ShoppingMath.discount(Double.NaN, 20.0, 10.0).finalPrice, 0.0)
  assertEquals(100.0, ShoppingMath.discount(100.0, Double.NaN, 0.0).finalPrice, 0.0)
  assertEquals(100.0, ShoppingMath.discount(100.0, 0.0, Double.POSITIVE_INFINITY).finalPrice, 0.0)
  assertEquals(0.0, ShoppingMath.split(Double.NaN, 10.0, 10.0, 2, SplitRounding.EXACT), 0.0)
  assertEquals(1237, WellnessMath.calculate(162.0, 52.0, 27, Double.NaN).bmr)
  assertEquals(1484, WellnessMath.calculate(162.0, 52.0, 27, Double.NaN).tdee)
 }
 @Test fun shoppingDiscountTaxAndSplit() { assertEquals(88.0,ShoppingMath.discount(100.0,20.0,10.0).finalPrice,.0001); assertEquals(12.0,ShoppingMath.discount(100.0,20.0,10.0).effectiveDiscountPercent,.0001); assertEquals(30.0,ShoppingMath.split(100.0,10.0,10.0,4,SplitRounding.EXACT),.0001) }
 @Test fun shoppingThresholdAndTaxRefundAreAppliedAfterDiscount() {
  val threshold = ShoppingMath.discount(250.0, 20.0, 0.0, 100.0, 10.0)
  assertEquals(200.0, threshold.discounted, .0001)
  assertEquals(20.0, threshold.thresholdDeduction, .0001)
  assertEquals(180.0, threshold.finalPrice, .0001)
  val refund = ShoppingMath.discount(100.0, 0.0, -8.0)
  assertEquals(92.0, refund.finalPrice, .0001)
 }
 @Test fun shoppingEffectiveDiscountIncludesTaxAndTaxRefund() {
  val taxed = ShoppingMath.discount(100.0, 20.0, 10.0)
  assertEquals(88.0, taxed.finalPrice, .0001)
  assertEquals(12.0, taxed.effectiveDiscountPercent, .0001)
  val refunded = ShoppingMath.discount(100.0, 20.0, -10.0)
  assertEquals(72.0, refunded.finalPrice, .0001)
  assertEquals(28.0, refunded.effectiveDiscountPercent, .0001)
 }
 @Test fun splitTaxAndTipCannotBecomeNegativeRefunds() {
  assertEquals(50.0, ShoppingMath.split(100.0, -10.0, -5.0, 2, SplitRounding.EXACT), .0001)
  assertEquals(0.0, ShoppingMath.split(-100.0, 0.0, 0.0, 2, SplitRounding.EXACT), .0001)
 }
 @Test fun splitRoundingModesAreDistinct() {
  assertEquals(25.0, ShoppingMath.split(100.0, 0.0, 0.0, 4, SplitRounding.EXACT), .0001)
  assertEquals(26.0, ShoppingMath.split(101.0, 0.0, 0.0, 4, SplitRounding.ROUND_UP), .0001)
  assertEquals(25.0, ShoppingMath.split(101.0, 0.0, 0.0, 4, SplitRounding.NEAREST), .0001)
  assertEquals(3.0, ShoppingMath.split(10.0, 0.0, 0.0, 4, SplitRounding.NEAREST), .0001)
 }
 @Test fun cycleForecastsAreConsistent() { val e=CycleMath.estimate(LocalDate.parse("2026-11-01"),28,5,LocalDate.parse("2026-11-14")); assertEquals(14,e.cycleDay); assertEquals(LocalDate.parse("2026-11-29"),e.nextPeriod); assertEquals(3,e.forecasts.size) }
 @Test fun cycleForecastCrossesYearAndLeapFebruaryCorrectly() {
  val e = CycleMath.estimate(LocalDate.parse("2027-12-31"), 28, 5, LocalDate.parse("2028-01-11"))
  assertEquals(12, e.cycleDay)
  assertEquals(LocalDate.parse("2028-01-28"), e.nextPeriod)
  assertEquals(LocalDate.parse("2028-01-14"), e.ovulation)
  assertEquals(LocalDate.parse("2028-01-28"), e.forecasts.first().periodStart)
  assertEquals(LocalDate.parse("2028-02-25"), e.forecasts[1].periodStart)
  assertEquals(LocalDate.parse("2028-02-29"), e.forecasts[1].periodEnd)
 }
 @Test fun cycleAndWellnessInputsRespectLegacyBounds() {
  val cycle = CycleMath.estimate(LocalDate.parse("2026-12-01"), 20, 11, LocalDate.parse("2026-12-02"))
  assertEquals(2, cycle.cycleDay)
  assertEquals(LocalDate.parse("2026-12-22"), cycle.nextPeriod)
  assertEquals(LocalDate.parse("2026-12-31"), cycle.forecasts.first().periodEnd)
  val wellness = WellnessMath.calculate(50.0, 10.0, 200, 1.2)
  assertEquals(30.0, wellness.bmi, .0001)
  assertEquals(264, wellness.bmr)
  assertEquals(1050, wellness.waterTargetMl)
 }
 @Test fun wellnessUsesFemaleMifflinStJeor() { val m=WellnessMath.calculate(162.0,52.0,27,1.375); assertEquals(1237,m.bmr); assertEquals(1701,m.tdee); assertEquals(1820,m.waterTargetMl) }
 @Test fun wellnessUnitConversionsMatchLegacyReference() {
  assertEquals(1.69, WellnessMath.mlToOz(50.0), .01)
  assertEquals(50.0, WellnessMath.ozToMl(1.6907), .05)
  assertEquals(38, WellnessMath.shoeEu(23.5))
  assertEquals(5.5, WellnessMath.shoeUsWomen(23.5), .0001)
 }

 @Test fun waterLogUpgradesLegacySingleDayValue() {
  val date = LocalDate.parse("2026-12-10")
  assertEquals(750, WaterIntakeLog.amount("2026-12-10|750", date))
  assertEquals(0, WaterIntakeLog.amount("2026-12-10|750", date.plusDays(1)))
 }
 @Test fun waterLogKeepsEachDayAndAccumulatesIndependently() {
  val first = LocalDate.parse("2026-12-09")
  val second = first.plusDays(1)
  val dayOne = WaterIntakeLog.add("", first, 500)
  val bothDays = WaterIntakeLog.add(dayOne, second, 250)
  val updated = WaterIntakeLog.add(bothDays, second, 500)
  assertEquals(500, WaterIntakeLog.amount(updated, first))
  assertEquals(750, WaterIntakeLog.amount(updated, second))
 }
 @Test fun waterLogClampsDecrementAndDailyMaximum() {
  val date = LocalDate.parse("2026-12-10")
  val negative = WaterIntakeLog.add("", date, -250)
  assertEquals(0, WaterIntakeLog.amount(negative, date))
  val capped = WaterIntakeLog.add("", date, Int.MAX_VALUE)
  assertEquals(100000, WaterIntakeLog.amount(capped, date))
 }
 @Test fun waterLogDropsRecordsOutsideRollingYearAndInvalidEntries() {
  val today = LocalDate.parse("2026-12-10")
  val old = today.minusDays(365)
  val recent = today.minusDays(1)
  val raw = "$old=100;$recent=250;invalid=20;2026-12-10=not-a-number"
  val updated = WaterIntakeLog.add(raw, today, 100)
  assertEquals(0, WaterIntakeLog.amount(updated, old))
  assertEquals(250, WaterIntakeLog.amount(updated, recent))
  assertEquals(100, WaterIntakeLog.amount(updated, today))
 }


 @Test fun waterLogPreservesFutureEntriesWhenSystemDateMovesBack() {
  val earlier = LocalDate.parse("2026-12-09")
  val later = earlier.plusDays(2)
  val existing = WaterIntakeLog.add("", later, 750)
  val updated = WaterIntakeLog.add(existing, earlier, 250)
  assertEquals(250, WaterIntakeLog.amount(updated, earlier))
  assertEquals(750, WaterIntakeLog.amount(updated, later))
 }

 @Test fun exchangeRatesRejectZeroNegativeAndNonFiniteValues() {
  val badSnapshots = listOf(
   RateSnapshot(mapOf("USD" to 1.0, "JPY" to 0.0), "bad", 1L, RateSource.LIVE),
   RateSnapshot(mapOf("USD" to 1.0, "JPY" to -1.0), "bad", 1L, RateSource.LIVE),
   RateSnapshot(mapOf("USD" to 1.0, "JPY" to Double.NaN), "bad", 1L, RateSource.LIVE),
   RateSnapshot(mapOf("USD" to 1.0, "JPY" to Double.POSITIVE_INFINITY), "bad", 1L, RateSource.LIVE)
  )
  badSnapshots.forEach { snapshot ->
   org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
    ExchangeRateMath.rate(snapshot, "USD", "JPY")
   }
  }
 }
 @Test fun shoppingThresholdRebateCannotMakeFinalPriceNegative() {
  val result = ShoppingMath.discount(100.0, 50.0, 0.0, 1.0, 99.0)
  assertEquals(50.0, result.discounted, .0001)
  assertEquals(50.0, result.thresholdDeduction, .0001)
  assertEquals(0.0, result.finalPrice, .0001)
  assertEquals(100.0, result.effectiveDiscountPercent, .0001)
 }
 @Test fun cycleFutureStartAndBoundaryLengthsRemainStable() {
  val future = CycleMath.estimate(LocalDate.parse("2026-12-20"), 45, 10, LocalDate.parse("2026-12-10"))
  assertEquals(1, future.cycleDay)
  assertEquals(LocalDate.parse("2027-02-03"), future.nextPeriod)
  assertEquals(55L, future.daysUntilNext)
  assertEquals(LocalDate.parse("2027-02-03"), future.forecasts.first().periodStart)
  assertEquals(LocalDate.parse("2027-02-12"), future.forecasts.first().periodEnd)
 }
 @Test fun wellnessClampsOutOfRangeInputsBeforeCalculating() {
  val metrics = WellnessMath.calculate(0.0, 0.0, -10, 0.0)
  assertEquals(30.0, metrics.bmi, .0001)
  assertEquals(704, metrics.bmr)
  assertEquals(704, metrics.tdee)
  assertEquals(1050, metrics.waterTargetMl)
 }
 @Test fun currencyFormattingHonorsOneDecimalOverride() {
  assertEquals("100.6", CurrencyCatalog.formatAmount(100.55, "USD", 1))
  assertEquals("1,234.6", CurrencyCatalog.formatAmount(1234.56, "USD", 1))
 }

 @Test fun waterLogDuplicateDatesUseLatestValidEntryAndIgnoreMalformedRows() {
  val date = LocalDate.parse("2026-12-10")
  val raw = "2026-12-10=100;bad-row;2026-12-10=350;2026-12-11=oops"
  assertEquals(350, WaterIntakeLog.amount(raw, date))
  assertEquals(0, WaterIntakeLog.amount(raw, date.plusDays(1)))
 }

}
