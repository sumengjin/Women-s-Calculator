package app.atelier.womenscalculator.nativeapp.core

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Expression evaluator ported from the original RouguangCalculate math engine.
 * Supports + - × ÷ ^, unary minus, √, %, π, parentheses and implicit multiplication.
 */
object MathEngine {
    private sealed interface Token {
        data class Number(val value: Double) : Token
        data class Operator(val value: Char) : Token
        data class Unary(val value: UnaryKind) : Token
        data object Percent : Token
        data object LeftParen : Token
        data object RightParen : Token
    }

    private enum class UnaryKind { NEGATE, SQRT }

    fun evaluate(expression: String): Double {
        if (expression.isBlank()) return 0.0
        val tokens = tokenize(expression)
        val parser = Parser(tokens)
        return clean(parser.parse())
    }

    fun preview(expression: String): String? {
        if (expression.isBlank() || expression.trim().matches(Regex("-?[0-9.]+"))) return null
        return runCatching { format(evaluate(expression)) }.getOrNull()
    }

    fun format(value: Double): String {
        require(value.isFinite()) { "數值超出範圍" }
        val n = clean(value)
        if (kotlin.math.abs(n) >= 1e12 || (kotlin.math.abs(n) > 0 && kotlin.math.abs(n) < 1e-9)) {
            return String.format(java.util.Locale.US, "%.6e", n).replace(Regex("\\.?0+e"), "e")
        }
        val plain = BigDecimal.valueOf(n).stripTrailingZeros().toPlainString()
        val parts = plain.split(".")
        val grouped = parts[0].reversed().chunked(3).joinToString(",").reversed()
        return if (parts.size > 1) "$grouped.${parts[1]}" else grouped
    }

    fun stripCommas(value: String) = value.replace(",", "")

    private fun clean(value: Double): Double {
        require(value.isFinite()) { "數值超出範圍" }
        if (kotlin.math.abs(value) < 1e-14) return 0.0
        return BigDecimal.valueOf(value).round(MathContext(12, RoundingMode.HALF_UP)).toDouble()
    }

    private fun canEndValue(token: Token?): Boolean =
        token is Token.Number || token == Token.RightParen || token == Token.Percent

    private fun needsImplicitMultiply(previous: Token?, next: Token): Boolean {
        val startsValue = next is Token.Number || next == Token.LeftParen ||
            (next is Token.Unary && next.value == UnaryKind.SQRT)
        return canEndValue(previous) && startsValue
    }

    private fun tokenize(source: String): List<Token> {
        val text = source.replace("×", "*").replace("÷", "/").replace("−", "-")
            .filterNot(Char::isWhitespace)
        val result = mutableListOf<Token>()
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                c.isDigit() || c == '.' -> {
                    val start = i
                    var dots = 0
                    while (i < text.length && (text[i].isDigit() || text[i] == '.')) {
                        if (text[i] == '.' && ++dots > 1) throw IllegalArgumentException("數字格式錯誤")
                        i++
                    }
                    if (i < text.length && (text[i] == 'e' || text[i] == 'E')) {
                        i++
                        if (i < text.length && (text[i] == '+' || text[i] == '-')) i++
                        val exponentStart = i
                        while (i < text.length && text[i].isDigit()) i++
                        require(i > exponentStart) { "數字格式錯誤" }
                    }
                    // A decimal point immediately after an exponent is part of a malformed
                    // numeric literal (for example 1e2.3), not implicit multiplication.
                    require(i >= text.length || text[i] != '.') { "數字格式錯誤" }
                    val raw = text.substring(start, i)
                    val numericValue = raw.toDoubleOrNull()
                    require(raw != "." && numericValue != null && numericValue.isFinite()) { "數字格式錯誤" }
                    val next = Token.Number(numericValue)
                    if (needsImplicitMultiply(result.lastOrNull(), next)) result += Token.Operator('*')
                    result += next
                }
                c == 'π' -> {
                    val next = Token.Number(Math.PI)
                    if (needsImplicitMultiply(result.lastOrNull(), next)) result += Token.Operator('*')
                    result += next
                    i++
                }
                c == '√' -> {
                    val next = Token.Unary(UnaryKind.SQRT)
                    if (needsImplicitMultiply(result.lastOrNull(), next)) result += Token.Operator('*')
                    result += next
                    i++
                }
                c == '(' -> {
                    if (needsImplicitMultiply(result.lastOrNull(), Token.LeftParen)) result += Token.Operator('*')
                    result += Token.LeftParen
                    i++
                }
                c == ')' -> { result += Token.RightParen; i++ }
                c == '%' -> { result += Token.Percent; i++ }
                c in "+-*/^" -> {
                    val previous = result.lastOrNull()
                    if (c == '-' && (previous == null || previous is Token.Operator || previous == Token.LeftParen || previous is Token.Unary)) {
                        result += Token.Unary(UnaryKind.NEGATE)
                    } else result += Token.Operator(c)
                    i++
                }
                else -> throw IllegalArgumentException("不支援的符號: $c")
            }
        }
        return result
    }

    private class Parser(private val tokens: List<Token>) {
        private var position = 0
        private fun peek() = tokens.getOrNull(position)
        private fun take() = tokens[position++]

        fun parse(): Double {
            if (tokens.isEmpty()) return 0.0
            val value = addSub()
            require(position == tokens.size) { "算式語法錯誤" }
            return value
        }

        private fun addSub(): Double {
            var value = multiplyDivide()
            while (peek() is Token.Operator && (peek() as Token.Operator).value in "+-") {
                val op = (take() as Token.Operator).value
                val rhs = multiplyDivide()
                value = if (op == '+') value + rhs else value - rhs
            }
            return value
        }

        private fun multiplyDivide(): Double {
            var value = power()
            while (peek() is Token.Operator && (peek() as Token.Operator).value in "*/") {
                val op = (take() as Token.Operator).value
                val rhs = power()
                if (op == '/') {
                    require(rhs != 0.0) { "無法除以零" }
                    value /= rhs
                } else value *= rhs
            }
            return value
        }

        private fun power(): Double {
            val base = unary()
            if (peek() is Token.Operator && (peek() as Token.Operator).value == '^') {
                take()
                return base.pow(power())
            }
            return base
        }

        private fun unary(): Double {
            val token = peek()
            if (token is Token.Unary) {
                take()
                val value = unary()
                return when (token.value) {
                    UnaryKind.NEGATE -> -value
                    UnaryKind.SQRT -> { require(value >= 0) { "負數無實數平方根" }; sqrt(value) }
                }
            }
            return postfix()
        }

        private fun postfix(): Double {
            var value = primary()
            while (peek() == Token.Percent) { take(); value /= 100.0 }
            return value
        }

        private fun primary(): Double = when (val token = peek()) {
            is Token.Number -> { take(); token.value }
            Token.LeftParen -> {
                take()
                val value = addSub()
                require(peek() == Token.RightParen) { "括號未閉合" }
                take()
                value
            }
            null -> throw IllegalArgumentException("算式尚未完整")
            else -> throw IllegalArgumentException("算式格式錯誤")
        }
    }
}
