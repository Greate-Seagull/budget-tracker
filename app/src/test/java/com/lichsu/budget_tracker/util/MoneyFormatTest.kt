package com.lichsu.budget_tracker.util

import java.util.concurrent.Callable
import java.util.concurrent.Executors
import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyFormatTest {
    @Test fun formattingKeepsVietnameseCurrencyAndPercentOutput() {
        assertEquals("5.000.000 đ", MoneyFormat.vnd(5_000_000))
        assertEquals("-123.456", MoneyFormat.number(-123_456))
        assertEquals("0", MoneyFormat.number(0))
        assertEquals("80%", MoneyFormat.percent(0.8))
        assertEquals("125,5%", MoneyFormat.percent(1.255))
    }

    @Test fun formattingIsSafeAcrossUiAndBackgroundThreads() {
        val workers = Executors.newFixedThreadPool(4)
        try {
            val jobs = List(8) { Callable {
                repeat(250) {
                    assertEquals("1.234.567.890", MoneyFormat.number(1_234_567_890))
                    assertEquals("-12.345 đ", MoneyFormat.vnd(-12_345))
                    assertEquals("80,5%", MoneyFormat.percent(0.805))
                }
            } }
            workers.invokeAll(jobs).forEach { it.get() }
        } finally { workers.shutdownNow() }
    }
}
