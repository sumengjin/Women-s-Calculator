package app.atelier.womenscalculator.nativeapp

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.atelier.womenscalculator.nativeapp.core.*
import app.atelier.womenscalculator.nativeapp.data.ExchangeRateRepository
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun FeatureScreen(title: String, onSaveToHistory: (String, String, String) -> Unit) {
    when (title) {
        "匯率轉換" -> CurrencyScreen(onSaveToHistory)
        "購物分帳" -> ShoppingScreen(onSaveToHistory)
        "週期估算" -> CycleScreen()
        "健康工具" -> WellnessScreen()
        else -> Text(title)
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun NumberField(label: String, value: String, onValue: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(value, onValue, modifier = modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
}

@Composable
private fun CurrencyPicker(label: String, selected: String, modifier: Modifier = Modifier, onSelected: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) { Text("$label：$selected", maxLines = 1) }
        DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
            CurrencyCatalog.all.forEach { currency ->
                DropdownMenuItem(text = { Text("${currency.code} · ${currency.name}") }, onClick = { onSelected(currency.code); expanded = false })
            }
        }
    }
}

@Composable
private fun CurrencyScreen(onSaveToHistory: (String, String, String) -> Unit) {
    val context = LocalContext.current
    val repository = remember(context) { ExchangeRateRepository(context) }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var snapshot by remember { mutableStateOf(RateSnapshot(ExchangeRateMath.fallback, "離線預設基準", 0L, RateSource.FALLBACK)) }
    var warning by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var amount by rememberLocalString("fx_amount", "100")
    var from by rememberLocalString("fx_from", "USD")
    var to by rememberLocalString("fx_to", "JPY")
    var customEnabledRaw by rememberLocalString("fx_custom_enabled", "false")
    val customEnabled = customEnabledRaw.toBoolean()
    var customRate by rememberLocalString("fx_custom_rate", "")
    fun refresh() {
        scope.launch {
            loading = true
            runCatching { repository.refresh() }.onSuccess { snapshot = it; warning = null }
                .onFailure { warning = "即時匯率更新失敗，保留目前資料。" }
            loading = false
        }
    }
    LaunchedEffect(repository) {
        val loaded = repository.load()
        snapshot = loaded.snapshot
        warning = loaded.warning
        loading = false
    }
    val value = amount.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val marketRate = ExchangeRateMath.rate(snapshot, from, to)
    val custom = customRate.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }
    val converted = if (customEnabled && custom != null) value * custom else ExchangeRateMath.convert(value, snapshot, from, to)
    val target = CurrencyCatalog.get(to)
    val sourceLabel = when (snapshot.source) { RateSource.LIVE -> "即時市場匯率"; RateSource.CACHE -> "本機快取匯率"; RateSource.FALLBACK -> "離線基準匯率" }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            SectionCard("全球匯率轉換") {
                Text("$sourceLabel · 更新日期：${snapshot.updatedAt}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                warning?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                NumberField("換算金額", amount, { amount = it })
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("100", "500", "1000", "10000").forEach { preset ->
                        FilterChip(
                            selected = amount == preset,
                            onClick = { amount = preset },
                            label = { Text(preset) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    CurrencyPicker("來源", from, Modifier.weight(1f)) { selected -> from = selected }
                    CurrencyPicker("目標", to, Modifier.weight(1f)) { selected -> to = selected }
                }
                OutlinedButton(
                    onClick = {
                        val oldFrom = from
                        from = to
                        to = oldFrom
                        val rate = customRate.toDoubleOrNull()
                        if (customEnabled && rate != null && rate > 0) customRate = (1.0 / rate).toString()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("⇄ 交換來源與目標幣別") }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(customEnabled, { enabled ->
                        if (enabled && customRate.isBlank()) {
                            customRate = if (marketRate >= 10.0) "%.2f".format(java.util.Locale.US, marketRate) else "%.4f".format(java.util.Locale.US, marketRate)
                        }
                        customEnabledRaw = enabled.toString()
                    })
                    Text("使用自訂刷卡匯率")
                }
                if (customEnabled) {
                    NumberField("1 $from = ? $to", customRate, { customRate = it })
                    if (custom == null) {
                        Text("請輸入大於 0 的有效匯率；目前結果暫以市場匯率計算。", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }
                }
                Text("${target.symbol} ${money(converted, to)}", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text(if (customEnabled && custom != null) "自訂匯率：1 $from = $custom $to" else "市場匯率：1 $from = ${money(marketRate, to)} $to", fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        onSaveToHistory("$amount $from → $to", "${money(converted, to)} $to", "匯率換算")
                    }, enabled = value > 0) { Text("存入紀錄") }
                    Button(onClick = { refresh() }, enabled = !loading, modifier = Modifier.weight(1f)) { Text(if (loading) "更新中…" else "更新即時匯率") }
                    OutlinedButton(onClick = { clipboard.setText(AnnotatedString("$amount $from = ${money(converted, to)} $to")) }) { Text("複製") }
                }
            }
        }
        item {
            SectionCard("多國幣別市場對照") {
                Text("列表固定使用市場匯率，不受上方自訂刷卡匯率影響。", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                listOf("USD", "EUR", "JPY", "KRW", "GBP", "TWD", "HKD", "CNY", "SGD", "THB").filter { it != from }.forEach { code ->
                    val meta = CurrencyCatalog.get(code)
                    Row(
                        Modifier.fillMaxWidth().clickable { to = code }.padding(vertical = 10.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("$code · ${meta.name}", fontWeight = FontWeight.SemiBold, color = if (code == to) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                            Text("1 $from = ${money(ExchangeRateMath.rate(snapshot, from, code), code)}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (code == to) Text("目前目標幣別", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                        }
                        Text("${meta.symbol} ${money(ExchangeRateMath.convert(value, snapshot, from, code), code)}", color = if (code == to) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

private fun money(value: Double, code: String, decimalsOverride: Int? = null): String =
    CurrencyCatalog.formatAmount(value, code, decimalsOverride)

@Composable
private fun ShoppingScreen(onSaveToHistory: (String, String, String) -> Unit) {
    val context = LocalContext.current
    val repository = remember(context) { ExchangeRateRepository(context) }
    var market by remember { mutableStateOf(RateSnapshot(ExchangeRateMath.fallback, "離線預設基準", 0L, RateSource.FALLBACK)) }
    var homeCurrency by rememberLocalString("shop_home_currency", "TWD")
    LaunchedEffect(repository) { market = repository.load().snapshot }
    val homeMeta = CurrencyCatalog.get(homeCurrency)
    var currency by rememberLocalString("shop_currency", "USD")
    var price by rememberLocalString("shop_price", "120")
    var discount by rememberLocalString("shop_discount", "20")
    var discountMode by rememberLocalString("shop_discount_mode", "off")
    var tax by rememberLocalString("shop_tax", "0")
    var threshold by rememberLocalString("shop_threshold", "")
    var rebate by rememberLocalString("shop_rebate", "")
    var billCurrency by rememberLocalString("split_currency", "USD")
    var bill by rememberLocalString("split_bill", "96")
    var billTax by rememberLocalString("split_tax", "0")
    var tipRate by rememberLocalString("split_tip_rate", "15")
    var customTip by rememberLocalString("split_custom_tip", "12")
    var people by rememberLocalString("split_people", "4")
    var rounding by rememberLocalString("split_rounding", "exact")
    val clipboard = LocalClipboardManager.current
    val activeTip = (if (tipRate == "-1") customTip.toDoubleOrNull() ?: 0.0 else tipRate.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    val billMeta = CurrencyCatalog.get(billCurrency)
    val meta = CurrencyCatalog.get(currency)
    val d = ShoppingMath.discount(price.toDoubleOrNull() ?: 0.0, discount.toDoubleOrNull() ?: 0.0, tax.toDoubleOrNull() ?: 0.0, threshold.toDoubleOrNull() ?: 0.0, rebate.toDoubleOrNull() ?: 0.0)
    val splitMode = when (rounding) { "nearest" -> SplitRounding.NEAREST; "ceil" -> SplitRounding.ROUND_UP; else -> SplitRounding.EXACT }
    val splitDecimals = if (rounding == "exact") billMeta.decimals else 0
    val peopleCount = (people.toIntOrNull() ?: 4).coerceIn(1, 30)
    val localTaxPercent = (billTax.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    val billSubtotal = (bill.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    val billTaxAmount = billSubtotal * localTaxPercent / 100.0
    val billTipAmount = billSubtotal * activeTip / 100.0
    val totalBill = billSubtotal + billTaxAmount + billTipAmount
    val split = ShoppingMath.split(billSubtotal, localTaxPercent, activeTip, peopleCount, splitMode)
    val fold = (100.0 - (discount.toDoubleOrNull() ?: 0.0)) / 10.0
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            SectionCard("旅行與海淘參考幣別") {
                Text("折扣與分帳結果會同步顯示約合金額，使用目前可用的市場匯率。", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                CurrencyPicker("參考本國幣別", homeCurrency) { homeCurrency = it }
            }
        }
        item {
            SectionCard("全球購物折扣與稅金") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(discountMode == "off", { discountMode = "off" }, label = { Text("% OFF") })
                    FilterChip(discountMode == "fold", { discountMode = "fold" }, label = { Text("亞洲折數") })
                }
                CurrencyPicker("計價幣別", currency) { currency = it }
                NumberField("商品原價", price, { price = it })
                NumberField(if (discountMode == "off") "折扣 % OFF" else "折扣幅度", discount, { discount = it })
                Text("目前折數：${String.format(java.util.Locale.US, "%.1f", fold)} 折", color = MaterialTheme.colorScheme.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(10, 15, 20, 25, 30, 50).forEach { value ->
                        FilterChip((discount.toDoubleOrNull() ?: 0.0) == value.toDouble(), { discount = value.toString() }, label = { Text(if (discountMode == "off") "$value%" else "${(100 - value) / 10}折") })
                    }
                }
                Slider(
                    value = (discount.toFloatOrNull() ?: 20f).coerceIn(0f, 90f),
                    onValueChange = { discount = it.toInt().toString() },
                    valueRange = 0f..90f,
                    steps = 89
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip((discount.toDoubleOrNull() ?: 0.0) == 25.0, { discount = "25" }, label = { Text("第二件半價") })
                    FilterChip((discount.toDoubleOrNull() ?: 0.0) == 50.0, { discount = "50" }, label = { Text("買一送一") })
                }
                NumberField("稅率（負數代表退稅）", tax, { tax = it })
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(tax == "0", { tax = "0" }, label = { Text("含稅 0%") })
                    FilterChip(tax == "10", { tax = "10" }, label = { Text("+10% 稅") })
                    FilterChip(tax == "-10", { tax = "-10" }, label = { Text("-10% 退稅") })
                }
                NumberField("滿額門檻（選填）", threshold, { threshold = it })
                NumberField("每門檻折抵金額（選填）", rebate, { rebate = it })
                Text("折扣後：${meta.symbol} ${money(d.discounted, currency)}")
                Text("門檻折抵：${meta.symbol} ${money(d.thresholdDeduction, currency)}")
                Text("稅金／退稅：${meta.symbol} ${money(d.taxAmount, currency)}")
                Text("最終應付", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${meta.symbol} ${money(d.finalPrice, currency)}", fontSize = 28.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                if (currency != homeCurrency) Text("約合 ${homeMeta.symbol} ${money(ExchangeRateMath.convert(d.finalPrice, market, currency, homeCurrency), homeCurrency)} $homeCurrency", fontSize = 13.sp)
                Text("折扣省下：${meta.symbol} ${money(d.saved, currency)} · 實質總折扣約 ${String.format(java.util.Locale.US, "%.1f", d.effectiveDiscountPercent)}% OFF", fontSize = 12.sp)
                OutlinedButton(onClick = {
                    onSaveToHistory("${meta.symbol}${money(price.toDoubleOrNull() ?: 0.0, currency)} · 折扣與稅務", "${meta.symbol} ${money(d.finalPrice, currency)}", "全球購物折扣")
                }, enabled = (price.toDoubleOrNull() ?: 0.0) > 0) { Text("存入計算紀錄") }
            }
        }
        item {
            SectionCard("聚餐小費與分帳") {
                CurrencyPicker("帳單幣別", billCurrency) { billCurrency = it }
                NumberField("帳單小計", bill, { bill = it })
                NumberField("稅率 %", billTax, { billTax = it })
                Text("小費／服務費")
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("0", "10", "15", "18", "20", "-1").forEach { value ->
                        FilterChip(tipRate == value, { tipRate = value }, label = { Text(if (value == "-1") "自訂" else "$value%") })
                    }
                }
                if (tipRate == "-1") NumberField("自訂小費 %", customTip, { customTip = it })
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("分攤人數")
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = { people = (peopleCount - 1).coerceAtLeast(1).toString() }, enabled = peopleCount > 1) { Text("−") }
                        Text("$peopleCount 位", fontWeight = FontWeight.SemiBold)
                        OutlinedButton(onClick = { people = (peopleCount + 1).coerceAtMost(30).toString() }, enabled = peopleCount < 30) { Text("+") }
                    }
                }
                Text("每人應付", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${billMeta.symbol} ${money(split, billCurrency, splitDecimals)}", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                if (billCurrency != homeCurrency) Text("約合 ${homeMeta.symbol} ${money(ExchangeRateMath.convert(split, market, billCurrency, homeCurrency), homeCurrency)} $homeCurrency／人", fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(rounding == "exact", { rounding = "exact" }, label = { Text("精確") })
                    FilterChip(rounding == "nearest", { rounding = "nearest" }, label = { Text("四捨五入") })
                    FilterChip(rounding == "ceil", { rounding = "ceil" }, label = { Text("無條件進位") })
                }
                OutlinedButton(onClick = {
                    onSaveToHistory("聚餐分帳 · $peopleCount 人 · $billCurrency", "${billMeta.symbol} ${money(split, billCurrency, splitDecimals)}／人", "聚餐分帳")
                    val detail = buildString {
                        append("聚餐分帳明細 ($billCurrency)\n")
                        append("帳單小計：${money(billSubtotal, billCurrency)}\n")
                        if (localTaxPercent > 0) append("稅金 (${localTaxPercent}%)：${money(billTaxAmount, billCurrency)}\n")
                        append("小費 / 服務費 (${activeTip}%)：${money(billTipAmount, billCurrency)}\n")
                        append("含稅費總計：${money(totalBill, billCurrency)}\n")
                        append("分攤人數：$peopleCount 位\n")
                        append("每人應付：${money(split, billCurrency, splitDecimals)}")
                        if (billCurrency != homeCurrency) append("\n約合 $homeCurrency：${homeMeta.symbol} ${money(ExchangeRateMath.convert(split, market, billCurrency, homeCurrency), homeCurrency)} / 人")
                    }
                    clipboard.setText(AnnotatedString(detail))
                }, modifier = Modifier.fillMaxWidth()) { Text("複製分帳明細") }
                Text("總計金額：${billMeta.symbol} ${money(totalBill, billCurrency)}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text("小費 ${activeTip}%：${billMeta.symbol} ${money(billTipAmount, billCurrency)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (localTaxPercent > 0) Text("稅金 ${localTaxPercent}%：${billMeta.symbol} ${money(billTaxAmount, billCurrency)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun CycleScreen() {
    val context = LocalContext.current
    var lastStart by rememberLocalString("cycle_last_start", LocalDate.now().minusDays(12).toString())
    var cycleText by rememberLocalString("cycle_length", "28")
    val cycle = cycleText.toIntOrNull()?.coerceIn(21, 45) ?: 28
    var periodText by rememberLocalString("cycle_period_length", "5")
    val period = periodText.toIntOrNull()?.coerceIn(2, 10) ?: 5
    val today = LocalDate.now()
    val date = runCatching { LocalDate.parse(lastStart) }.getOrDefault(today)
        .takeUnless { it.isAfter(today) } ?: today
    LaunchedEffect(lastStart, today) {
        if (lastStart != date.toString()) lastStart = date.toString()
    }
    val estimate = CycleMath.estimate(date, cycle, period, today)
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            SectionCard("經期日曆推算") {
                Text("資料僅保存在本機，不會上傳。日期格式 YYYY-MM-DD。", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = {
                    val picker = DatePickerDialog(context, { _, year, month, day ->
                        lastStart = LocalDate.of(year, month + 1, day).toString()
                    }, date.year, date.monthValue - 1, date.dayOfMonth)
                    picker.datePicker.maxDate = System.currentTimeMillis()
                    picker.show()
                }, modifier = Modifier.fillMaxWidth()) { Text("選擇最近一次經期開始日：$lastStart") }
                StepperRow("平均週期長度", cycle, "天", 21, 45) { cycleText = it.toString() }
                StepperRow("平均經期天數", period, "天", 2, 10) { periodText = it.toString() }
                Text("目前第 ${estimate.cycleDay} 天 · ${estimate.phase}", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text(estimate.phaseTip)
                Text("預計下次經期：${estimate.nextPeriod}（約 ${estimate.daysUntilNext} 天後）")
                Text("預估排卵日：${estimate.ovulation}")
                Text("參考易孕期：${estimate.fertileStart} – ${estimate.fertileEnd}")
            }
        }
        item {
            SectionCard("未來三次週期預估") {
                estimate.forecasts.forEachIndexed { index, f ->
                    Text("第 ${index + 1} 次：${f.periodStart} – ${f.periodEnd}")
                    Text("排卵日 ${f.ovulation} · 易孕期 ${f.fertileStart} – ${f.fertileEnd}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (index < 2) HorizontalDivider()
                }
            }
        }
        item { Text("週期推算依固定日數模型估算，可能因壓力、作息或個人體質而提前或延後；僅供日常規劃參考，非醫療診斷或避孕依據。", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun StepperRow(title: String, value: Int, suffix: String, min: Int, max: Int, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title)
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { onChange((value - 1).coerceAtLeast(min)) }, contentPadding = PaddingValues(horizontal = 12.dp)) { Text("−") }
            Text("$value $suffix", Modifier.padding(horizontal = 10.dp), fontWeight = FontWeight.SemiBold)
            OutlinedButton(onClick = { onChange((value + 1).coerceAtMost(max)) }, contentPadding = PaddingValues(horizontal = 12.dp)) { Text("+") }
        }
    }
}

@Composable
private fun WellnessScreen() {
    var height by rememberLocalString("wellness_height", "162")
    var weight by rememberLocalString("wellness_weight", "52")
    var age by rememberLocalString("wellness_age", "27")
    var activityText by rememberLocalString("wellness_activity", "1.375")
    val activity = activityText.toFloatOrNull() ?: 1.375f
    val today = LocalDate.now()
    val todayKey = today.toString()
    var waterRecord by rememberLocalString("wellness_water_daily", "$todayKey|0")
    val water = WaterIntakeLog.amount(waterRecord, today)
    val recentWaterRecords = WaterIntakeLog.decode(waterRecord).entries
        .sortedByDescending { it.key }
        .take(7)
    var ml by rememberLocalString("wellness_ml", "50")
    var oz by rememberLocalString("wellness_oz", "1.69")
    var shoe by rememberLocalString("wellness_shoe", "23.5")
    // Match the legacy calculator: blank, invalid, or zero entries use the original defaults.
    val heightInput = height.toDoubleOrNull()?.takeIf { it != 0.0 } ?: 160.0
    val weightInput = weight.toDoubleOrNull()?.takeIf { it != 0.0 } ?: 50.0
    val ageInput = age.toIntOrNull()?.takeIf { it != 0 } ?: 26
    val metrics = WellnessMath.calculate(heightInput, weightInput, ageInput, activity.toDouble())
    val bmiLabel = when { metrics.bmi < 18.5 -> "體重偏輕"; metrics.bmi < 24 -> "標準範圍"; metrics.bmi < 27 -> "微幅過重"; else -> "體重過重" }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            SectionCard("女性體態與代謝估算") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField("身高 cm", height, { height = it }, Modifier.weight(1f))
                    NumberField("體重 kg", weight, { weight = it }, Modifier.weight(1f))
                    NumberField("年齡", age, { age = it }, Modifier.weight(1f))
                }
                Text("日常活動量")
                listOf(
                    1.2f to "久坐辦公（少運動）",
                    1.375f to "輕度活動（每週 1–3 天）",
                    1.55f to "中度運動（每週 3–5 天）",
                    1.725f to "高度運動（每週 6–7 天）"
                ).forEach { (factor, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = activity == factor, onClick = { activityText = factor.toString() })
                        Text(label)
                    }
                }
                Text("BMI：%.1f · %s".format(java.util.Locale.US, metrics.bmi, bmiLabel), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                val heightMeters = heightInput.coerceIn(100.0, 220.0) / 100.0
                Text("BMI 18.5–24 的參考體重：約 %.1f–%.1f kg".format(java.util.Locale.US, 18.5 * heightMeters * heightMeters, 24.0 * heightMeters * heightMeters), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("基礎代謝 BMR：${metrics.bmr} kcal／日")
                Text("每日總消耗 TDEE：約 ${metrics.tdee} kcal／日")
                Text("溫和熱量參考值：約 ${metrics.gentleCut} kcal／日")
                Text("以上為公式估算，不是醫療診斷。", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            SectionCard("每日飲水紀錄") {
                Text("建議參考目標：${metrics.waterTargetMl} ml")
                LinearProgressIndicator(progress = { (water.toFloat() / metrics.waterTargetMl.coerceAtLeast(1)).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                Text("$water ml · ${(water * 100 / metrics.waterTargetMl.coerceAtLeast(1)).coerceAtMost(100)}%")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { waterRecord = WaterIntakeLog.add(waterRecord, today, 250) }, modifier = Modifier.weight(1f)) { Text("+250 ml") }
                    Button(onClick = { waterRecord = WaterIntakeLog.add(waterRecord, today, 500) }, modifier = Modifier.weight(1f)) { Text("+500 ml") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { waterRecord = WaterIntakeLog.add(waterRecord, today, -250) }, modifier = Modifier.weight(1f)) { Text("−250 ml") }
                    OutlinedButton(onClick = { waterRecord = WaterIntakeLog.add(waterRecord, today, -water) }, modifier = Modifier.weight(1f)) { Text("歸零") }
                }
                Text("最近 7 天紀錄", fontWeight = FontWeight.SemiBold)
                recentWaterRecords.forEach { entry ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(entry.key.toString(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${entry.value} ml")
                    }
                }
            }
        }
        item {
            SectionCard("容量與鞋碼換算") {
                NumberField("毫升 ml", ml, {
                    ml = it
                    val amount = it.toDoubleOrNull()
                    oz = amount?.let { value -> "%.2f".format(java.util.Locale.US, WellnessMath.mlToOz(value)) } ?: ""
                })
                NumberField("液量盎司 fl oz", oz, {
                    oz = it
                    val amount = it.toDoubleOrNull()
                    ml = amount?.let { value -> "%.1f".format(java.util.Locale.US, WellnessMath.ozToMl(value)) } ?: ""
                })
                NumberField("腳長 cm", shoe, { shoe = it })
                val cm = (shoe.toDoubleOrNull() ?: 23.5).coerceIn(21.5, 26.5)
                Slider(
                    value = cm.toFloat(),
                    onValueChange = { shoe = "%.1f".format(java.util.Locale.US, it) },
                    valueRange = 21.5f..26.5f,
                    steps = 9
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("21.5 cm", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("26.5 cm", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("女鞋參考：EU ${WellnessMath.shoeEu(cm)} · US ${"%.1f".format(java.util.Locale.US, WellnessMath.shoeUsWomen(cm))}")
                Text("鞋碼因品牌與版型不同，請以實際試穿為準。", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
