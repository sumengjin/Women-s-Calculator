package app.atelier.womenscalculator.nativeapp.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.atelier.womenscalculator.nativeapp.core.ExchangeRateMath
import app.atelier.womenscalculator.nativeapp.core.RateSnapshot
import app.atelier.womenscalculator.nativeapp.core.RateSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

private val Context.exchangeRateStore by preferencesDataStore(name = "womens_calculator_fx")

internal fun isRateCacheFresh(fetchedAtMillis: Long, nowMillis: Long, ttlMillis: Long): Boolean =
    fetchedAtMillis > 0L && ttlMillis > 0L && nowMillis >= fetchedAtMillis &&
        nowMillis - fetchedAtMillis < ttlMillis

internal fun formatRateUpdateDate(rawDate: String): String? = runCatching {
    val normalized = rawDate.trim()
    val parser = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.US).apply {
        isLenient = false
    }
    val position = ParsePosition(0)
    val parsed = parser.parse(normalized, position) ?: return@runCatching null
    if (position.index != normalized.length) return@runCatching null
    SimpleDateFormat("yyyy/MM/dd", Locale.TAIWAN).apply {
        timeZone = TimeZone.getTimeZone("Asia/Taipei")
    }.format(parsed)
}.getOrNull()

data class ExchangeRateLoadResult(val snapshot: RateSnapshot, val warning: String? = null)

class ExchangeRateRepository(context: Context) {
    private val store = context.applicationContext.exchangeRateStore
    private val cacheKey = stringPreferencesKey("exchange_rates_usd_v1")
    private val client = OkHttpClient()
    private val ttlMillis = 6 * 60 * 60 * 1000L

    suspend fun cached(): RateSnapshot? {
        val raw = store.data.first()[cacheKey] ?: return null
        return runCatching { decode(raw, RateSource.CACHE) }.getOrNull()
    }

    suspend fun load(): ExchangeRateLoadResult {
        val cached = cached()
        if (cached != null && isRateCacheFresh(cached.fetchedAtMillis, System.currentTimeMillis(), ttlMillis)) {
            return ExchangeRateLoadResult(cached)
        }
        return try {
            ExchangeRateLoadResult(refresh())
        } catch (error: Exception) {
            ExchangeRateLoadResult(
                cached ?: RateSnapshot(ExchangeRateMath.fallback, "離線預設基準", 0L, RateSource.FALLBACK),
                "無法取得即時匯率，正在使用本機快取或離線基準匯率。"
            )
        }
    }

    suspend fun refresh(): RateSnapshot = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("https://open.er-api.com/v6/latest/USD")
            .header("Accept", "application/json")
            .build()
        val snapshot = client.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "HTTP ${response.code}" }
            val body = response.body?.string() ?: error("匯率資料為空")
            val json = JSONObject(body)
            check(json.optString("result") == "success") { "匯率資料格式無效" }
            val rateObject = json.optJSONObject("rates") ?: error("缺少匯率欄位")
            val rates = buildMap {
                val keys = rateObject.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val value = rateObject.optDouble(key, Double.NaN)
                    if (value.isFinite() && value > 0) put(key, value)
                }
            }
            check(rates["USD"] == 1.0 && rates.size > 1) { "匯率資料不完整" }
            val rawDate = json.optString("time_last_update_utc")
            val dateText = formatRateUpdateDate(rawDate) ?: "更新日期未提供"
            RateSnapshot(rates, dateText, System.currentTimeMillis(), RateSource.LIVE)
        }
        store.edit { preferences -> preferences[cacheKey] = encode(snapshot) }
        snapshot
    }

    private fun encode(snapshot: RateSnapshot): String = JSONObject().apply {
        put("updatedAt", snapshot.updatedAt)
        put("fetchedAtMillis", snapshot.fetchedAtMillis)
        put("rates", JSONObject(snapshot.rates))
    }.toString()

    private fun decode(raw: String, source: RateSource): RateSnapshot {
        val json = JSONObject(raw)
        val obj = json.getJSONObject("rates")
        val rates = buildMap {
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = obj.optDouble(key, Double.NaN)
                if (value.isFinite() && value > 0) put(key, value)
            }
        }
        require(rates["USD"] == 1.0 && rates.size > 1)
        return RateSnapshot(rates, json.optString("updatedAt", "快取匯率"), json.optLong("fetchedAtMillis"), source)
    }
}
