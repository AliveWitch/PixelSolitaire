package com.example.pixelsolitaire

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

// Статус ежедневного задания.
data class DailyChallengeStatus(
    val completedToday: Boolean,
    val currentStreak: Int,
    val bestStreak: Int,
)

object DailyChallengeStorage {

    private const val PREFS_NAME = "daily_prefs"
    private const val KEY_LAST_COMPLETED_DATE = "lastCompletedDate"
    private const val KEY_CURRENT_STREAK = "currentStreak"
    private const val KEY_BEST_STREAK = "bestStreak"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // Возвращает состояние ежедневного задания.
    fun load(context: Context): DailyChallengeStatus {
        val preferences = prefs(context)
        val lastDate = preferences.getString(KEY_LAST_COMPLETED_DATE, null)
        val today = today()
        val yesterday = yesterday()
        val storedStreak = preferences.getInt(KEY_CURRENT_STREAK, 0)

        val currentStreak = when (lastDate) {
            today, yesterday -> storedStreak
            else -> 0
        }

        return DailyChallengeStatus(
            completedToday = lastDate == today,
            currentStreak = currentStreak,
            bestStreak = preferences.getInt(KEY_BEST_STREAK, 0),
        )
    }

    // Отмечает выполнение задания дня и обновляет серию.
    fun recordCompletion(context: Context): DailyChallengeStatus {
        val preferences = prefs(context)
        val lastDate = preferences.getString(KEY_LAST_COMPLETED_DATE, null)
        val today = today()
        val yesterday = yesterday()

        if (lastDate == today) {
            return load(context)
        }

        val currentStreak = if (lastDate == yesterday) {
            preferences.getInt(KEY_CURRENT_STREAK, 0) + 1
        } else {
            1
        }
        val bestStreak = maxOf(preferences.getInt(KEY_BEST_STREAK, 0), currentStreak)

        preferences.edit()
            .putString(KEY_LAST_COMPLETED_DATE, today)
            .putInt(KEY_CURRENT_STREAK, currentStreak)
            .putInt(KEY_BEST_STREAK, bestStreak)
            .apply()

        return DailyChallengeStatus(
            completedToday = true,
            currentStreak = currentStreak,
            bestStreak = bestStreak,
        )
    }

    // Возвращает seed для расклада сегодняшнего задания.
    fun todaySeed(): Long {
        val today = today().replace("-", "")
        return today.toLong()
    }

    // Возвращает сегодняшнюю дату в формате yyyy-MM-dd.
    private fun today(): String {
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return format.format(Calendar.getInstance().time)
    }

    // Возвращает вчерашнюю дату в формате yyyy-MM-dd.
    private fun yesterday(): String {
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.DAY_OF_YEAR, -1)
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return format.format(calendar.time)
    }
}
