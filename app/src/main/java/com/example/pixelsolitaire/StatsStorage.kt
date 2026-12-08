package com.example.pixelsolitaire

import android.content.Context

// Статистика партий, которая хранится локально на устройстве.
data class GameStats(
    val gamesPlayed: Int = 0,
    val gamesWon: Int = 0,
    val currentWinStreak: Int = 0,
    val bestWinStreak: Int = 0,
    val bestTimeSeconds: Long? = null,
    val bestMoves: Int? = null,
) {
    // Процент побед среди сыгранных партий.
    val winRatePercent: Int
        get() = if (gamesPlayed == 0) 0 else ((gamesWon * 100f) / gamesPlayed).toInt()
}

object StatsStorage {

    private const val PREFS_NAME = "stats_prefs"
    private const val KEY_GAMES_PLAYED = "gamesPlayed"
    private const val KEY_GAMES_WON = "gamesWon"
    private const val KEY_CURRENT_WIN_STREAK = "currentWinStreak"
    private const val KEY_BEST_WIN_STREAK = "bestWinStreak"
    private const val KEY_BEST_TIME_SECONDS = "bestTimeSeconds"
    private const val KEY_BEST_MOVES = "bestMoves"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // Возвращает сохранённую статистику.
    fun load(context: Context): GameStats {
        val preferences = prefs(context)
        val bestTime = preferences.getLong(KEY_BEST_TIME_SECONDS, -1L)
        val bestMoves = preferences.getInt(KEY_BEST_MOVES, -1)

        return GameStats(
            gamesPlayed = preferences.getInt(KEY_GAMES_PLAYED, 0),
            gamesWon = preferences.getInt(KEY_GAMES_WON, 0),
            currentWinStreak = preferences.getInt(KEY_CURRENT_WIN_STREAK, 0),
            bestWinStreak = preferences.getInt(KEY_BEST_WIN_STREAK, 0),
            bestTimeSeconds = bestTime.takeIf { it >= 0L },
            bestMoves = bestMoves.takeIf { it >= 0 },
        )
    }

    // Увеличивает счётчик начатых партий.
    fun recordGameStarted(context: Context) {
        val stats = load(context)
        save(context, stats.copy(gamesPlayed = stats.gamesPlayed + 1))
    }

    // Фиксирует победу и обновляет рекорды.
    fun recordWin(context: Context, moves: Int, elapsedSeconds: Long) {
        val stats = load(context)
        val nextStreak = stats.currentWinStreak + 1
        val bestTime = when (val current = stats.bestTimeSeconds) {
            null -> elapsedSeconds
            else -> minOf(current, elapsedSeconds)
        }
        val bestMoves = when (val current = stats.bestMoves) {
            null -> moves
            else -> minOf(current, moves)
        }

        save(
            context,
            stats.copy(
                gamesWon = stats.gamesWon + 1,
                currentWinStreak = nextStreak,
                bestWinStreak = maxOf(stats.bestWinStreak, nextStreak),
                bestTimeSeconds = bestTime,
                bestMoves = bestMoves,
            )
        )
    }

    // Сбрасывает серию побед, если партия не была выиграна.
    fun resetWinStreak(context: Context) {
        val stats = load(context)
        if (stats.currentWinStreak == 0) return
        save(context, stats.copy(currentWinStreak = 0))
    }

    // Очищает статистику партий.
    fun clear(context: Context) {
        prefs(context).edit().clear().apply()
    }

    // Сохраняет статистику в SharedPreferences.
    private fun save(context: Context, stats: GameStats) {
        val editor = prefs(context).edit()
            .putInt(KEY_GAMES_PLAYED, stats.gamesPlayed)
            .putInt(KEY_GAMES_WON, stats.gamesWon)
            .putInt(KEY_CURRENT_WIN_STREAK, stats.currentWinStreak)
            .putInt(KEY_BEST_WIN_STREAK, stats.bestWinStreak)

        if (stats.bestTimeSeconds == null) {
            editor.remove(KEY_BEST_TIME_SECONDS)
        } else {
            editor.putLong(KEY_BEST_TIME_SECONDS, stats.bestTimeSeconds)
        }

        if (stats.bestMoves == null) {
            editor.remove(KEY_BEST_MOVES)
        } else {
            editor.putInt(KEY_BEST_MOVES, stats.bestMoves)
        }

        editor.apply()
    }
}
