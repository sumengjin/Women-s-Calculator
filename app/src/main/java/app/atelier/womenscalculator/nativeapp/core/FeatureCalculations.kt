package app.atelier.womenscalculator.nativeapp.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private fun finiteOrZero(value: Double): Double = if (value.isFinite()) value else 0.0

data class CurrencyInfo(val code: String, val symbol: String, val name: String, val decimals: Int)
object CurrencyCatalog {
    val all = listOf(
        CurrencyInfo("USD", "$", "美元", 2), CurrencyInfo("EUR", "€", "歐元", 2),
        CurrencyInfo("JPY", "¥", "日圓", 0), CurrencyInfo("KRW", "₩", "韓元", 0),
        CurrencyInfo("GBP", "£", "英鎊", 2), CurrencyInfo("TWD", "NT$", "新台幣", 0),
        CurrencyInfo("HKD", "HK$", "港元", 2), CurrencyInfo("CNY", "¥", "人民幣", 2),
        CurrencyInfo("SGD", "S$", "新加坡幣", 2), CurrencyInfo("THB", "฿", "泰銖", 2),
        CurrencyInfo("AUD", "A$", "澳幣", 2), CurrencyInfo("CAD", "C$", "加幣", 2),
        CurrencyInfo("CHF", "CHF", "瑞士法郎", 2), CurrencyInfo("MYR", "RM", "馬來西亞令吉", 2),
        CurrencyInfo("VND", "₫", "越南盾", 0), CurrencyInfo("NZD", "NZ$", "紐西蘭幣", 2),
        CurrencyInfo("PHP", "₱", "菲律賓披索", 2), CurrencyInfo("IDR", "Rp", "印尼盾", 0),
        CurrencyInfo("INR", "₹", "印度盧比", 2)
    )
    fun get(code: String) = all.firstOrNull { it.code == code } ?: CurrencyInfo(code, code, code, 2)
    fun formatAmount(value: Double, code: String, decimalsOverride: Int? = null): String {
        val decimals = (decimalsOverride ?: get(code).decimals).coerceIn(0, 2)
        val safeValue = if (value.isFinite()) value else 0.0
        val formatted = String.format(java.util.Locale.US, if (decimals == 0) "%,.0f" else "%,.2f", safeValue)
        return if (decimals == 0) formatted else formatted.trimEnd('0').trimEnd('.')
    }
}
enum class RateSource { LIVE, CACHE, FALLBACK }
data class RateSnapshot(val rates: Map<String, Double>, val updatedAt: String, val fetchedAtMillis: Long, val source: RateSource)
object ExchangeRateMath {
    val fallback = mapOf("USD" to 1.0, "EUR" to .94, "JPY" to 154.5, "KRW" to 1395.0, "GBP" to .79, "TWD" to 32.5, "HKD" to 7.78, "CNY" to 7.24, "SGD" to 1.34, "THB" to 34.8, "AUD" to 1.54, "CAD" to 1.4, "CHF" to .88, "MYR" to 4.47, "VND" to 25400.0, "NZD" to 1.7, "PHP" to 58.8, "IDR" to 15900.0, "INR" to 84.4)
    fun rate(snapshot: RateSnapshot, from: String, to: String): Double {
        if (from == to) return 1.0
        val a = snapshot.rates[from] ?: fallback[from]
            ?: error("不支援的來源幣別：$from")
        val b = snapshot.rates[to] ?: fallback[to]
            ?: error("不支援的目標幣別：$to")
        require(a.isFinite() && a > 0 && b.isFinite() && b > 0) { "匯率資料無效" }
        val result = b / a
        require(result.isFinite() && result > 0.0) { "匯率資料無效" }
        return result
    }
    fun convert(amount: Double, snapshot: RateSnapshot, from: String, to: String): Double {
        val converted = finiteOrZero(amount) * rate(snapshot, from, to)
        return finiteOrZero(converted)
    }
}
data class DiscountResult(val discounted: Double, val thresholdDeduction: Double, val taxAmount: Double, val finalPrice: Double, val saved: Double, val effectiveDiscountPercent: Double)
object ShoppingMath {
    fun discount(original: Double, offPercent: Double, taxPercent: Double, thresholdAmount: Double = 0.0, thresholdDeduct: Double = 0.0): DiscountResult {
        val price = max(0.0, finiteOrZero(original))
        val discountRate = finiteOrZero(offPercent).coerceIn(0.0, 100.0)
        val safeTaxPercent = finiteOrZero(taxPercent)
        val safeThreshold = max(0.0, finiteOrZero(thresholdAmount))
        val safeDeduction = max(0.0, finiteOrZero(thresholdDeduct))
        val discounted = price * (1.0 - discountRate / 100.0)
        val times = if (safeThreshold > 0 && safeDeduction > 0 && discounted >= safeThreshold) kotlin.math.floor(discounted / safeThreshold) else 0.0
        val rebate = min(discounted, finiteOrZero(times * safeDeduction))
        val afterRebate = max(0.0, discounted - rebate)
        val tax = finiteOrZero(afterRebate * safeTaxPercent / 100.0)
        val final = max(0.0, finiteOrZero(afterRebate + tax))
        return DiscountResult(discounted, rebate, tax, final, max(0.0, price - afterRebate), if (price > 0) max(0.0, (1.0 - final / price) * 100.0) else 0.0)
    }
    fun split(amount: Double, taxPercent: Double, tipPercent: Double, people: Int, rounding: SplitRounding): Double {
        val safeAmount = max(0.0, finiteOrZero(amount))
        val safeTax = max(0.0, finiteOrZero(taxPercent))
        val safeTip = max(0.0, finiteOrZero(tipPercent))
        val total = finiteOrZero(safeAmount * (1.0 + safeTax / 100.0 + safeTip / 100.0))
        val raw = finiteOrZero(total / max(1, people))
        return when (rounding) { SplitRounding.EXACT -> raw; SplitRounding.ROUND_UP -> ceil(raw); SplitRounding.NEAREST -> raw.roundToInt().toDouble() }
    }
}
enum class SplitRounding { EXACT, ROUND_UP, NEAREST }
data class CycleForecast(val periodStart: LocalDate, val periodEnd: LocalDate, val ovulation: LocalDate, val fertileStart: LocalDate, val fertileEnd: LocalDate)
data class CycleEstimate(val cycleDay: Int, val phase: String, val phaseTip: String, val nextPeriod: LocalDate, val daysUntilNext: Long, val ovulation: LocalDate, val fertileStart: LocalDate, val fertileEnd: LocalDate, val forecasts: List<CycleForecast>)
object CycleMath {
    fun estimate(lastStart: LocalDate, cycleLength: Int, periodLength: Int, today: LocalDate = LocalDate.now()): CycleEstimate {
        val cycle = cycleLength.coerceIn(21, 45); val period = periodLength.coerceIn(2, 10)
        val diff = ChronoUnit.DAYS.between(lastStart, today)
        val index = if (diff >= 0) diff / cycle.toLong() else 0L
        val currentStart = lastStart.plusDays(index * cycle.toLong())
        val day = if (diff >= 0) (diff % cycle.toLong()).toInt() + 1 else 1
        val ovOffset = max(10, cycle - 14); val ov = currentStart.plusDays(ovOffset.toLong())
        val fertileStart = ov.minusDays(4); val fertileEnd = ov.plusDays(1)
        val (phase, tip) = when {
            day <= period -> "月經期" to "留意保暖、補充水分與含鐵食材，保持充足睡眠。"
            day in (ovOffset - 4)..(ovOffset + 1) -> "排卵與易孕期" to "維持規律作息，留意身體變化。"
            day > ovOffset + 1 -> "黃體期" to "可留意水腫與情緒變化，適度伸展並減少過鹹飲食。"
            else -> "濾泡期" to "體力與專注力可能逐步回升，安排適度活動並補充水分。"
        }
        val next = currentStart.plusDays(cycle.toLong())
        val forecasts = (1L..3L).map { step -> val start = currentStart.plusDays(step * cycle); val date = start.plusDays(ovOffset.toLong()); CycleForecast(start, start.plusDays(period - 1L), date, date.minusDays(4), date.plusDays(1)) }
        return CycleEstimate(day, phase, tip, next, ChronoUnit.DAYS.between(today, next), ov, fertileStart, fertileEnd, forecasts)
    }
}
data class WellnessMetrics(val bmi: Double, val bmr: Int, val tdee: Int, val gentleCut: Int, val waterTargetMl: Int)
object WellnessMath {
    fun calculate(heightCm: Double, weightKg: Double, age: Int, activityFactor: Double): WellnessMetrics {
        val h = finiteOrZero(heightCm).coerceIn(100.0, 220.0); val w = finiteOrZero(weightKg).coerceIn(30.0, 180.0); val a = age.coerceIn(12, 100)
        val safeActivity = if (activityFactor.isFinite()) activityFactor.coerceIn(1.0, 2.5) else 1.2
        val hm = h / 100.0; val bmr = (10 * w + 6.25 * h - 5 * a - 161).roundToInt(); val tdee = (bmr * safeActivity).roundToInt()
        return WellnessMetrics(w / (hm * hm), bmr, tdee, max(bmr, tdee - 300), (w * 35).roundToInt())
    }
    fun mlToOz(ml: Double) = ml / 29.5735
    fun ozToMl(oz: Double) = oz * 29.5735
    fun shoeEu(cm: Double) = ((cm + 1.5) * 1.5).roundToInt()
    fun shoeUsWomen(cm: Double) = cm - 18.0
}

/**
 * Stores daily water intake as date=millilitres entries separated by semicolons.
 * The previous single-day "date|amount" value is accepted for a safe in-place upgrade.
 */
object WaterIntakeLog {
    private const val RETENTION_DAYS = 365L
    private const val MAX_DAILY_ML = 100_000

    fun decode(raw: String): Map<LocalDate, Int> {
        if (raw.isBlank()) return emptyMap()
        val entries = if ('|' in raw && '=' !in raw) listOf(raw) else raw.split(';')
        val result = sortedMapOf<LocalDate, Int>()
        entries.forEach { entry ->
            val separator = if ('=' in entry) '=' else '|'
            val parts = entry.split(separator, limit = 2)
            if (parts.size != 2) return@forEach
            val date = runCatching { LocalDate.parse(parts[0]) }.getOrNull() ?: return@forEach
            val amount = parts[1].toIntOrNull()?.coerceIn(0, MAX_DAILY_ML) ?: return@forEach
            result[date] = amount
        }
        return result
    }

    fun amount(raw: String, date: LocalDate): Int = decode(raw)[date] ?: 0

    fun add(raw: String, date: LocalDate, deltaMl: Int): String {
        val records = decode(raw).toMutableMap()
        val next = ((records[date] ?: 0).toLong() + deltaMl.toLong())
            .coerceIn(0L, MAX_DAILY_ML.toLong()).toInt()
        records[date] = next
        val earliest = date.minusDays(RETENTION_DAYS - 1)
        records.keys.removeAll { it.isBefore(earliest) }
        return records.toSortedMap().entries.joinToString(";") { (day, amount) -> "$day=$amount" }
    }
}
