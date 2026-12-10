package app.atelier.womenscalculator.nativeapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusable
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalClipboardManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sin
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.atelier.womenscalculator.nativeapp.core.MathEngine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { WomensCalculatorApp() }
    }
}

private val Rose = Color(0xFFB44B63)
private val Canvas = Color(0xFFFAF7F5)
private val Ink = Color(0xFF2A1F23)
private val Muted = Color(0xFF8C777E)

private fun playCalculatorKeySound(key: String, enabled: Boolean, kindOverride: String? = null) {
    if (!enabled) return
    val kind = kindOverride ?: when (key) {
        "AC", "⌫" -> "clear"
        "=" -> "equal"
        "+", "−", "×", "÷", "%", "±", "(", ")", "√(", "π", "x²", "1/x" -> "op"
        else -> "digit"
    }
    CalculatorKeySound.play(kind)
}

private object CalculatorKeySound {
    private const val SAMPLE_RATE = 44_100

    fun play(kind: String) {
        val duration = when (kind) {
            "digit" -> 0.030
            "op" -> 0.038
            "equal" -> 0.120
            else -> 0.045
        }
        val peak = if (kind == "equal") 0.045 else if (kind == "clear") 0.030 else 0.035
        val decay = when (kind) {
            "digit" -> 0.028
            "op" -> 0.035
            "equal" -> 0.110
            else -> 0.040
        }
        val count = (SAMPLE_RATE * duration).toInt()
        val pcm = ShortArray(count)
        var phase = 0.0

        for (i in pcm.indices) {
            val time = i.toDouble() / SAMPLE_RATE
            val frequency = when (kind) {
                "digit" -> 640.0 * exp(ln(320.0 / 640.0) * (time / 0.025).coerceAtMost(1.0))
                "op" -> 520.0 * exp(ln(280.0 / 520.0) * (time / 0.032).coerceAtMost(1.0))
                "equal" -> if (time < 0.040) 587.33 else 880.0
                else -> 360.0 * exp(ln(210.0 / 360.0) * (time / 0.035).coerceAtMost(1.0))
            }
            phase += 2.0 * PI * frequency / SAMPLE_RATE
            val envelope = peak * exp(ln(0.001 / peak) * (time / decay).coerceAtMost(1.0))
            pcm[i] = (sin(phase) * envelope * Short.MAX_VALUE).toInt().toShort()
        }

        val player = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        }.getOrNull() ?: return

        try {
            val written = player.write(pcm, 0, pcm.size)
            if (written <= 0) {
                player.release()
                return
            }
            player.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener {
                override fun onMarkerReached(track: AudioTrack) {
                    runCatching { track.stop() }
                    track.release()
                }
                override fun onPeriodicNotification(track: AudioTrack) = Unit
            })
            player.setNotificationMarkerPosition(written)
            player.play()
        } catch (_: Exception) {
            runCatching { player.release() }
        }
    }
}

private data class HistoryEntry(val expression: String, val result: String, val note: String = "", val time: Long = System.currentTimeMillis(), val id: String = UUID.randomUUID().toString())

private fun historyToJson(items: List<HistoryEntry>): String {
    val seenIds = mutableSetOf<String>()
    return JSONArray().apply {
        items.asSequence().take(200).mapNotNull { entry ->
            val expression = entry.expression.trim()
            val result = entry.result.trim()
            if (expression.isEmpty() || result.isEmpty()) return@mapNotNull null
            var id = entry.id.trim().ifBlank { UUID.randomUUID().toString() }
            if (!seenIds.add(id)) {
                id = UUID.randomUUID().toString()
                seenIds.add(id)
            }
            entry.copy(
                expression = expression,
                result = result,
                note = entry.note.take(32),
                time = entry.time.coerceAtLeast(0L),
                id = id
            )
        }.take(50).forEach { entry ->
            put(JSONObject()
                .put("expression", entry.expression)
                .put("result", entry.result)
                .put("note", entry.note)
                .put("time", entry.time)
                .put("id", entry.id))
        }
    }.toString()
}

private fun historyFromJson(raw: String): List<HistoryEntry> = runCatching {
    val array = JSONArray(raw)
    val seenIds = mutableSetOf<String>()
    (0 until minOf(array.length(), 200)).mapNotNull { index ->
        val item = array.optJSONObject(index) ?: return@mapNotNull null
        if (!item.has("expression") || item.isNull("expression") ||
            !item.has("result") || item.isNull("result")) return@mapNotNull null
        val expression = item.optString("expression").trim()
        val result = item.optString("result").trim()
        if (expression.isEmpty() || result.isEmpty()) return@mapNotNull null
        var id = item.optString("id").trim().ifBlank { UUID.randomUUID().toString() }
        if (!seenIds.add(id)) {
            id = UUID.randomUUID().toString()
            seenIds.add(id)
        }
        HistoryEntry(
            expression = expression,
            result = result,
            note = item.optString("note").take(32),
            time = item.optLong("time", 0L).coerceAtLeast(0L),
            id = id
        )
    }.take(50)
}.getOrDefault(emptyList())

@Composable
private fun WomensCalculatorApp() {
    var selected by rememberLocalString("active_tab", "計算器")
    var expression by rememberLocalString("calculator_expression", "")
    var result by rememberLocalString("calculator_result", "0")
    var themeId by rememberLocalString("theme_id", "rose-porcelain")
    var evaluatedRaw by rememberLocalString("calculator_evaluated", "false")
    val evaluated = evaluatedRaw.toBoolean()
    var error by remember { mutableStateOf<String?>(null) }
    var scientificRaw by rememberLocalString("calculator_scientific", "false")
    val scientific = scientificRaw.toBoolean()
    var soundEnabledRaw by rememberLocalString("calculator_sound_enabled", "true")
    val soundEnabled = soundEnabledRaw.toBoolean()
    var themeMenu by remember { mutableStateOf(false) }
    val palette = NativeThemes.get(themeId)
    val scheme = if (palette.dark) darkColorScheme(
        primary = palette.accent, onPrimary = Color(0xFF1C1116), background = palette.canvas,
        surface = palette.surface, onSurface = palette.text, surfaceVariant = palette.surfaceVariant,
        onSurfaceVariant = palette.muted
    ) else lightColorScheme(
        primary = palette.accent, onPrimary = Color.White, background = palette.canvas,
        surface = palette.surface, onSurface = palette.text, surfaceVariant = palette.surfaceVariant,
        onSurfaceVariant = palette.muted
    )
    val historyStorage = rememberLocalStringWithReady("calculator_history", "[]")
    var historyJson by historyStorage.first
    val historyReady = historyStorage.second
    val historyRestored = remember { mutableStateOf(false) }
    val history = remember { mutableStateListOf<HistoryEntry>() }
    LaunchedEffect(historyJson, historyReady.value) {
        if (historyReady.value) {
            val restored = historyFromJson(historyJson)
            history.clear()
            history.addAll(restored)
            historyRestored.value = true
        }
    }

    MaterialTheme(colorScheme = scheme) {
        Scaffold(containerColor = palette.canvas, topBar = {
            Column(Modifier.fillMaxWidth().background(palette.surface).padding(horizontal = 18.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Women's Calculator", color = palette.text, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                    Box {
                        TextButton(onClick = { themeMenu = true }, enabled = historyRestored.value) { Text("外觀色調", color = palette.accent) }
                        DropdownMenu(expanded = themeMenu, onDismissRequest = { themeMenu = false }) {
                            NativeThemes.all.forEach { option ->
                                DropdownMenuItem(
                                    text = { Column { Text(option.name); Text(option.subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) } },
                                    onClick = { themeId = option.id; themeMenu = false },
                                    trailingIcon = { if (themeId == option.id) Text("✓", color = palette.accent) }
                                )
                            }
                        }
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("計算器", "購物分帳", "匯率轉換", "週期估算", "健康工具").forEach { tab ->
                        FilterChip(selected = selected == tab, onClick = { selected = tab }, enabled = historyRestored.value, label = { Text(tab, fontSize = 12.sp) })
                    }
                }
            }
        }) { padding ->
            if (!historyRestored.value) {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = palette.accent)
                }
            } else if (selected == "計算器") {
                CalculatorScreen(
                    Modifier.padding(padding), expression, result, evaluated, error, scientific,
                    onExpression = { expression = it }, onResult = { result = it },
                    onEvaluated = { evaluatedRaw = it.toString() }, onError = { error = it },
                    onScientific = { scientificRaw = it.toString() }, onHistoryChanged = { updated ->
                        history.clear()
                        history.addAll(updated.take(50))
                        historyJson = historyToJson(history)
                    }, onHistory = { entry ->
                        history.add(0, entry)
                        while (history.size > 50) history.removeAt(history.lastIndex)
                        historyJson = historyToJson(history)
                    }, history = history, soundEnabled = soundEnabled,
                    onSound = { soundEnabledRaw = (!soundEnabled).toString() }
                )
            } else {
                Box(Modifier.padding(padding)) {
                    FeatureScreen(selected) { expressionText, resultText, note ->
                        history.add(0, HistoryEntry(expressionText, resultText, note))
                        while (history.size > 50) history.removeAt(history.lastIndex)
                        historyJson = historyToJson(history)
                    }
                }
            }
        }
    }
}

@Composable
private fun CalculatorScreen(
    modifier: Modifier, expression: String, result: String, evaluated: Boolean, error: String?,
    scientific: Boolean, onExpression: (String) -> Unit, onResult: (String) -> Unit,
    onEvaluated: (Boolean) -> Unit, onError: (String?) -> Unit, onScientific: (Boolean) -> Unit,
    onHistory: (HistoryEntry) -> Unit, onHistoryChanged: (List<HistoryEntry>) -> Unit, history: List<HistoryEntry>, soundEnabled: Boolean, onSound: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val preview = if (!evaluated) MathEngine.preview(expression) else null
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    val basicKeyHandler: (String) -> Unit = { key ->
        onError(null)
        if (key != "=") playCalculatorKeySound(key, soundEnabled)
        when (key) {
            "AC" -> { onExpression(""); onResult("0"); onEvaluated(false) }
            "⌫" -> {
                if (evaluated) { onExpression(""); onResult("0"); onEvaluated(false) }
                else {
                    val nextExpression = expression.dropLast(1)
                    onExpression(nextExpression)
                    if (nextExpression.isEmpty()) onResult("0")
                }
            }
            "±" -> {
                if (evaluated) {
                    val current = MathEngine.stripCommas(result)
                    val numeric = current.toDoubleOrNull()
                    if (numeric != null && numeric != 0.0) {
                        onExpression(if (numeric < 0) current.removePrefix("-") else "−($current)")
                        onResult(MathEngine.format(-numeric))
                        onEvaluated(true)
                    }
                } else {
                    onExpression(when {
                        expression.startsWith("−") || expression.startsWith("-") -> expression.drop(1)
                        expression.isBlank() -> "−"
                        else -> "−($expression)"
                    })
                    onEvaluated(false)
                }
            }
            "%" -> {
                if (evaluated) {
                    val nextExpression = MathEngine.stripCommas(result) + "%"
                    runCatching {
                        val formatted = MathEngine.format(MathEngine.evaluate(nextExpression))
                        onExpression(nextExpression); onResult(formatted); onEvaluated(true)
                        onHistory(HistoryEntry(nextExpression, formatted))
                    }.onFailure { onError(it.message ?: "計算錯誤") }
                } else if (expression.lastOrNull()?.let { it.isDigit() || it == ')' || it == '%' || it == 'π' } == true) {
                    onExpression(expression + "%")
                    onEvaluated(false)
                }
            }
            "=" -> if (expression.isBlank()) Unit else runCatching {
                val value = MathEngine.evaluate(expression)
                val formatted = MathEngine.format(value)
                onResult(formatted); onExpression(expression); onEvaluated(true)
                if (!expression.matches(Regex("[0-9.]+"))) onHistory(HistoryEntry(expression, formatted))
                playCalculatorKeySound(key, soundEnabled, "equal")
            }.onFailure {
                playCalculatorKeySound(key, soundEnabled, "clear")
                onError(it.message ?: "計算錯誤")
            }
            "+", "−", "×", "÷" -> {
                val source = if (evaluated) MathEngine.stripCommas(result) else expression
                val nextExpression = when {
                    source.isBlank() -> if (key == "−") "−" else "0$key"
                    source.last() == '(' && key != "−" -> source
                    source.last() in "+−×÷" -> source.dropLast(1) + key
                    else -> source + key
                }
                onExpression(nextExpression)
                onEvaluated(false)
            }
            else -> {
                if (evaluated) {
                    val initial = if (key == ".") "0." else key
                    onExpression(initial); onResult(initial); onEvaluated(false)
                } else if (key == ".") {
                    val lastSegment = expression.split(Regex("[+−×÷()^√]")).last()
                    if (!lastSegment.contains(".")) onExpression(if (lastSegment.isEmpty()) expression + "0." else expression + ".")
                } else {
                    onExpression(if (expression == "0") key else expression + key)
                }
            }
        }
    }
    val keyboardModifier = Modifier
        .focusRequester(focusRequester)
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) {
                false
            } else {
                val key = when (event.key) {
                    Key.Zero, Key.NumPad0 -> "0"
                    Key.One, Key.NumPad1 -> "1"
                    Key.Two, Key.NumPad2 -> "2"
                    Key.Three, Key.NumPad3 -> "3"
                    Key.Four, Key.NumPad4 -> "4"
                    Key.Five, Key.NumPad5 -> "5"
                    Key.Six, Key.NumPad6 -> "6"
                    Key.Seven, Key.NumPad7 -> "7"
                    Key.Eight, Key.NumPad8 -> "8"
                    Key.Nine, Key.NumPad9 -> "9"
                    Key.Period, Key.NumPadDot -> "."
                    Key.Plus, Key.NumPadAdd -> "+"
                    Key.Minus, Key.NumPadSubtract -> "−"
                    Key.Multiply, Key.NumPadMultiply -> "×"
                    Key.Slash, Key.NumPadDivide -> "÷"
                    Key.Enter, Key.NumPadEnter, Key.Equals, Key.NumPadEquals -> if (event.isShiftPressed && event.key == Key.Equals) "+" else "="
                    Key.Backspace, Key.Delete -> "⌫"
                    Key.Escape -> "AC"
                    else -> when {
                        event.isShiftPressed && event.key == Key.Five -> "%"
                        event.isShiftPressed && event.key == Key.Nine -> "("
                        event.isShiftPressed && event.key == Key.Zero -> ")"
                        else -> null
                    }
                }
                if (key == null) false else { basicKeyHandler(key); true }
            }
        }
        .focusable()
    Column(modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp).then(keyboardModifier)) {
        Surface(Modifier.fillMaxWidth().weight(1f), shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("標準計算", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { clipboard.setText(AnnotatedString(MathEngine.stripCommas(if (evaluated) result else preview ?: expression.ifBlank { result }))) }) { Text("複製數值") }
                            Text(if (soundEnabled) "音效開" else "音效關", color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable { onSound() }.padding(8.dp))
                            Text(if (scientific) "基本" else "科學", color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable { onScientific(!scientific) }.padding(8.dp))
                        }
                    }
                    Spacer(Modifier.height(28.dp))
                    Text(expression.ifBlank { "0" }, Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.onSurface, fontSize = 28.sp, textAlign = TextAlign.End, fontFamily = FontFamily.Monospace)
                    Spacer(Modifier.height(12.dp))
                    Text(error ?: preview ?: result, Modifier.fillMaxWidth(), color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 34.sp, textAlign = TextAlign.End, fontWeight = FontWeight.Medium, fontFamily = FontFamily.Monospace)
                }
                if (history.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("計算紀錄（最多 50 筆）", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                        Row {
                            TextButton(onClick = { clipboard.setText(AnnotatedString(history.joinToString("\n") { it.expression + " = " + it.result })) }) { Text("複製全部") }
                            TextButton(onClick = { onHistoryChanged(emptyList()) }) { Text("清除") }
                        }
                    }
                    LazyColumn(Modifier.heightIn(max = 168.dp)) {
                        items(history, key = { it.id }) { item ->
                            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f).clickable {
                                        playCalculatorKeySound("1", soundEnabled)
                                        val raw = MathEngine.stripCommas(item.result)
                                        if (evaluated || expression.isBlank()) {
                                            onExpression(raw); onResult(item.result); onEvaluated(false)
                                        } else {
                                            onExpression(expression + raw); onEvaluated(false)
                                        }
                                        onError(null)
                                    }) {
                                        Text(item.expression, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 1)
                                        Text("= " + item.result, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                    TextButton(onClick = { clipboard.setText(AnnotatedString(MathEngine.stripCommas(item.result))) }) { Text("複製") }
                                    TextButton(onClick = { onHistoryChanged(history.filterNot { it.id == item.id }) }) { Text("刪除") }
                                }
                                OutlinedTextField(value = item.note, onValueChange = { note -> onHistoryChanged(history.map { if (it.id == item.id) it.copy(note = note.take(32)) else it }) }, modifier = Modifier.fillMaxWidth(), placeholder = { Text("新增備忘") }, singleLine = true, textStyle = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (scientific) {
            val sci = listOf("(", ")", "√(", "π", "x²", "1/x", "%", "⌫")
            KeyGrid(sci, 4, Modifier.height(52.dp)) { key ->
                if (key !in listOf("⌫", "%")) playCalculatorKeySound(key, soundEnabled)
                onError(null)
                when (key) {
                    "⌫", "%" -> basicKeyHandler(key)
                    "x²" -> {
                        if (evaluated) {
                            val nextExpression = "(${MathEngine.stripCommas(result)})^2"
                            runCatching {
                                val formatted = MathEngine.format(MathEngine.evaluate(nextExpression))
                                onExpression(nextExpression); onResult(formatted); onEvaluated(true)
                                onHistory(HistoryEntry(nextExpression, formatted))
                            }.onFailure { onError(it.message ?: "計算錯誤") }
                        } else {
                            onExpression("${expression.ifBlank { "0" }}^2")
                            onEvaluated(false)
                        }
                    }
                    "1/x" -> {
                        val target = if (evaluated) MathEngine.stripCommas(result) else expression.ifBlank { "0" }
                        val nextExpression = "1÷($target)"
                        runCatching {
                            val formatted = MathEngine.format(MathEngine.evaluate(nextExpression))
                            onExpression(nextExpression); onResult(formatted); onEvaluated(true)
                            onHistory(HistoryEntry(nextExpression, formatted))
                        }.onFailure { onError(it.message ?: "無法除以零") }
                    }
                    else -> { onExpression(if (evaluated && key in listOf("(", "√(", "π")) key else expression + key); onEvaluated(false); onError(null) }
                }
            }
            Spacer(Modifier.height(7.dp))
        }
        val keys = listOf("AC", "±", "%", "÷", "7", "8", "9", "×", "4", "5", "6", "−", "1", "2", "3", "+", "0", ".", "⌫", "=")
        KeyGrid(keys, 4, Modifier.weight(1f), onKey = basicKeyHandler)
    }
}

@Composable
private fun KeyGrid(keys: List<String>, columns: Int, modifier: Modifier = Modifier, onKey: (String) -> Unit) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        keys.chunked(columns).forEach { row ->
            Row(Modifier.weight(1f, fill = true), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                row.forEach { key ->
                    val utility = key in listOf("AC", "±", "%", "⌫", "(", ")")
                    val operator = key in listOf("÷", "×", "−", "+", "=")
                    Surface(
                        Modifier.weight(1f).fillMaxHeight().clickable { onKey(key) },
                        shape = RoundedCornerShape(17.dp),
                        color = when { key == "=" -> MaterialTheme.colorScheme.primary; operator -> MaterialTheme.colorScheme.surfaceVariant; utility -> MaterialTheme.colorScheme.surfaceVariant; else -> MaterialTheme.colorScheme.surface }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(key, color = if (key == "=") MaterialTheme.colorScheme.onPrimary else if (operator) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun FeaturePlaceholder(modifier: Modifier, title: String) {
    Column(modifier.fillMaxSize().padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, color = Ink, fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
        Text("此功能正在從 RouguangCalculate 移植為原生 Kotlin 模組。", color = Muted, fontSize = 14.sp)
        Text("保留原始計算規則與本機資料設計；匯率功能會支援即時網路、離線快取與手動更新。", color = Ink, fontSize = 14.sp)
    }
}
