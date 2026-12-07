package com.esing.jizhang.util

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 安全的四则运算求值器，供记账键盘实时求和使用。
 * 支持 + - × ÷ 与小括号，不执行任何脚本代码。
 */
object Calculator {

    fun evaluate(expression: String): Double? {
        val normalized = normalize(expression)
        if (normalized.isBlank()) return null
        val parser = Parser(normalized)
        val value = runCatching { parser.parseExpression() }.getOrNull() ?: return null
        if (!parser.atEnd()) return null
        if (!value.isFinite()) return null
        return value
    }

    /** 求值并保留两位小数，用于把计算结果回填到输入框 */
    fun evaluateForDisplay(expression: String): String? {
        val value = evaluate(expression) ?: return null
        return BigDecimal.valueOf(roundMoney(value))
            .setScale(2, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
    }

    /** 去掉末尾运算符，用于实时预览和保存前整理表达式 */
    fun trimTrailingOperators(expression: String): String {
        return expression.trimEnd('+', '-', '*', '/', '×', '÷', '.')
    }

    private fun normalize(expression: String): String {
        return expression
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace(" ", "")
    }

    private class Parser(private val text: String) {
        private var index = 0

        fun atEnd(): Boolean = index >= text.length

        fun parseExpression(): Double {
            var value = parseTerm()
            while (true) {
                when (peek()) {
                    '+' -> {
                        index++
                        value += parseTerm()
                    }
                    '-' -> {
                        index++
                        value -= parseTerm()
                    }
                    else -> return value
                }
            }
        }

        private fun parseTerm(): Double {
            var value = parseFactor()
            while (true) {
                when (peek()) {
                    '*' -> {
                        index++
                        value *= parseFactor()
                    }
                    '/' -> {
                        index++
                        val divisor = parseFactor()
                        if (divisor == 0.0) throw ArithmeticException("divide by zero")
                        value /= divisor
                    }
                    else -> return value
                }
            }
        }

        private fun parseFactor(): Double {
            when (val char = peek()) {
                '+' -> {
                    index++
                    return parseFactor()
                }
                '-' -> {
                    index++
                    return -parseFactor()
                }
                '(' -> {
                    index++
                    val value = parseExpression()
                    if (peek() != ')') throw IllegalArgumentException("missing parenthesis")
                    index++
                    return value
                }
                else -> {
                    if (char == null) throw IllegalArgumentException("unexpected end")
                    val start = index
                    var dots = 0
                    while (peek()?.let { it.isDigit() || it == '.' } == true) {
                        if (text[index] == '.') dots++
                        if (dots > 1) throw IllegalArgumentException("bad number")
                        index++
                    }
                    if (start == index) throw IllegalArgumentException("bad token")
                    return text.substring(start, index).toDouble()
                }
            }
        }

        private fun peek(): Char? = if (index < text.length) text[index] else null
    }
}
