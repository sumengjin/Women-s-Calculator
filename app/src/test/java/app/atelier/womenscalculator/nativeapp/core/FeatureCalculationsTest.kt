package app.atelier.womenscalculator.nativeapp.core
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
class FeatureCalculationsTest {
 @Test fun currencyUsesUsdPivot() { val s=RateSnapshot(mapOf("USD" to 1.0,"JPY" to 150.0,"EUR" to .9),"today",1L,RateSource.LIVE); assertEquals(166.6666666667,ExchangeRateMath.convert(1.0,s,"EUR","JPY"),.0001) }
 @Test fun shoppingDiscountTaxAndSplit() { assertEquals(88.0,ShoppingMath.discount(100.0,20.0,10.0).finalPrice,.0001); assertEquals(30.0,ShoppingMath.split(100.0,10.0,10.0,4,SplitRounding.EXACT),.0001) }
 @Test fun cycleForecastsAreConsistent() { val e=CycleMath.estimate(LocalDate.parse("2026-11-01"),28,5,LocalDate.parse("2026-11-14")); assertEquals(14,e.cycleDay); assertEquals(LocalDate.parse("2026-11-29"),e.nextPeriod); assertEquals(3,e.forecasts.size) }
 @Test fun wellnessUsesFemaleMifflinStJeor() { val m=WellnessMath.calculate(162.0,52.0,27,1.375); assertEquals(1237,m.bmr); assertEquals(1701,m.tdee); assertEquals(1820,m.waterTargetMl) }
}
