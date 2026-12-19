package com.lichsu.budget_tracker.util

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

object MoneyFormat {
    private val vietnamese = Locale.forLanguageTag("vi-VN")
    // NumberFormat is expensive to construct and is not thread safe.
    private val numbers = ThreadLocal.withInitial { NumberFormat.getIntegerInstance(vietnamese) }
    private val percentages = ThreadLocal.withInitial {
        NumberFormat.getPercentInstance(vietnamese).apply { maximumFractionDigits = 1 }
    }

    fun vnd(amount: Long): String = "${number(amount)} đ"

    fun number(amount: Long): String = numbers.get()!!.format(amount)

    fun percent(ratio: Double): String = percentages.get()!!.format(ratio)
}

/** "+1,000" / "-1,000" / "0". */
fun formatAmount(amount: Long, format: NumberFormat): String {
    val sign = when {
        amount == 0L -> ""
        amount > 0L -> "+"
        else -> "-"
    }
    return sign + format.format(abs(amount))
}
