package com.example.data.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object Formatters {
    private val indianLocale = Locale("en", "IN")

    fun formatInr(amount: Long): String {
        if (amount <= 0L) return "Unverified"
        val formatter = NumberFormat.getCurrencyInstance(indianLocale).apply {
            maximumFractionDigits = 0
        }
        return formatter.format(amount)
    }

    fun formatInrOrDash(amount: Long): String {
        if (amount <= 0L) return "—"
        val formatter = NumberFormat.getCurrencyInstance(indianLocale).apply {
            maximumFractionDigits = 0
        }
        return formatter.format(amount)
    }

    fun todayIso(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    fun offsetDaysIso(baseIso: String, deltaDays: Int): String {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            val date = sdf.parse(baseIso) ?: Date()
            Calendar.getInstance().apply {
                time = date
                add(Calendar.DAY_OF_YEAR, deltaDays)
            }.let { sdf.format(it.time) }
        } catch (_: Exception) {
            baseIso
        }
    }

    fun isValidIsoDate(value: String): Boolean {
        if (value.isBlank()) return false
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            val parsed = sdf.parse(value) ?: return false
            val formatted = sdf.format(parsed)
            formatted == value.trim()
        } catch (_: Exception) {
            false
        }
    }

    fun displayDate(iso: String): String {
        if (iso.isBlank()) return "Not set"
        return try {
            val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            val outFmt = SimpleDateFormat("dd MMM yyyy", Locale.US)
            inFmt.parse(iso)?.let { outFmt.format(it) } ?: iso
        } catch (_: Exception) {
            iso
        }
    }

    fun daysUntil(isoDate: String): Int? {
        if (!isValidIsoDate(isoDate)) return null
        return try {
            val utc = java.util.TimeZone.getTimeZone("UTC")
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                isLenient = false
                timeZone = utc
            }
            val target = sdf.parse(isoDate.trim()) ?: return null
            val today = sdf.parse(todayIso()) ?: return null
            val diffMs = target.time - today.time
            kotlin.math.round(diffMs.toDouble() / 86_400_000.0).toInt()
        } catch (_: Exception) {
            null
        }
    }

    fun daysUntilNextAnnualDate(isoDate: String): Int? {
        if (!isValidIsoDate(isoDate)) return null
        return try {
            val utc = java.util.TimeZone.getTimeZone("UTC")
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                isLenient = false
                timeZone = utc
            }
            val birth = sdf.parse(isoDate.trim()) ?: return null
            val today = Calendar.getInstance(utc).apply {
                time = sdf.parse(todayIso()) ?: return null
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            val src = Calendar.getInstance(utc).apply { time = birth }
            val next = Calendar.getInstance(utc).apply {
                set(Calendar.YEAR, today.get(Calendar.YEAR))
                set(Calendar.MONTH, src.get(Calendar.MONTH))
                set(Calendar.DAY_OF_MONTH, src.get(Calendar.DAY_OF_MONTH).coerceAtMost(
                    getActualMaximum(Calendar.DAY_OF_MONTH)
                ))
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            if (next.before(today)) {
                next.add(Calendar.YEAR, 1)
            }
            kotlin.math.round((next.timeInMillis - today.timeInMillis).toDouble() / 86_400_000.0).toInt()
        } catch (_: Exception) {
            null
        }
    }

    fun nextRecurringDate(isoDate: String, repeat: com.example.data.model.RepeatSchedule): String? {
        if (!isValidIsoDate(isoDate) || repeat == com.example.data.model.RepeatSchedule.NONE) return null
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            val cal = Calendar.getInstance().apply {
                time = sdf.parse(isoDate) ?: return null
                when (repeat) {
                    com.example.data.model.RepeatSchedule.DAILY -> add(Calendar.DAY_OF_YEAR, 1)
                    com.example.data.model.RepeatSchedule.WEEKLY -> add(Calendar.WEEK_OF_YEAR, 1)
                    com.example.data.model.RepeatSchedule.MONTHLY -> add(Calendar.MONTH, 1)
                    com.example.data.model.RepeatSchedule.NONE -> Unit
                }
            }
            sdf.format(cal.time)
        } catch (_: Exception) {
            null
        }
    }
}
