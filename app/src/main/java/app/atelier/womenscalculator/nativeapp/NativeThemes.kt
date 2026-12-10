package app.atelier.womenscalculator.nativeapp

import androidx.compose.ui.graphics.Color

data class NativeTheme(
    val id: String, val name: String, val subtitle: String, val dark: Boolean,
    val canvas: Color, val surface: Color, val surfaceVariant: Color,
    val text: Color, val muted: Color, val accent: Color
)

object NativeThemes {
    val all = listOf(
        NativeTheme("rose-porcelain", "柔霧粉瓷", "淺粉瓷白 · 玫瑰木紅", false, Color(0xFFFAF7F5), Color.White, Color(0xFFF4EEEC), Color(0xFF2A1F23), Color(0xFF8C777E), Color(0xFFB44B63)),
        NativeTheme("oat-latte", "燕麥奶茶", "溫潤米白 · 烘焙焦糖", false, Color(0xFFF9F7F4), Color.White, Color(0xFFF1ECE4), Color(0xFF2B241E), Color(0xFF8B7D6F), Color(0xFF9A553A)),
        NativeTheme("sage-linen", "鼠尾草白", "亞麻淺綠 · 深森鼠尾草", false, Color(0xFFF5F7F5), Color.White, Color(0xFFEAF0EC), Color(0xFF1D2824), Color(0xFF73857E), Color(0xFF366353)),
        NativeTheme("velvet-plum", "絲絨夜櫻", "深邃梅黑 · 暮色櫻粉", true, Color(0xFF161316), Color(0xFF201B20), Color(0xFF2A232A), Color(0xFFF5EEF2), Color(0xFF9A8A93), Color(0xFFDF8498))
    )
    fun get(id: String) = all.firstOrNull { it.id == id } ?: all.first()
}
