package com.example.pixelsolitaire

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.pixelsolitaire.databinding.ActivityStatsBinding
import java.util.Locale

class StatsActivity : AppCompatActivity() {

    private var _binding: ActivityStatsBinding? = null

    private val binding: ActivityStatsBinding
        get() = _binding!!

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        _binding = ActivityStatsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBack.setOnClickListener { finish() }
        renderStats()

        val windowInsetsController =
            WindowCompat.getInsetsController(window, window.decorView)

        // Позволяет временно показать статус-бар при свайпе сверху
        windowInsetsController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

        // Скрывает только статус-бар
        windowInsetsController.hide(WindowInsetsCompat.Type.statusBars())
    }

    // Показывает текущую статистику партий.
    private fun renderStats() {
        val stats = StatsStorage.load(this)

        binding.tvGamesPlayedValue.text = stats.gamesPlayed.toString()
        binding.tvGamesWonValue.text = stats.gamesWon.toString()
        binding.tvWinRateValue.text = getString(R.string.stats_percent_value, stats.winRatePercent)
        binding.tvCurrentStreakValue.text = stats.currentWinStreak.toString()
        binding.tvBestStreakValue.text = stats.bestWinStreak.toString()
        binding.tvBestTimeValue.text = stats.bestTimeSeconds?.let { formatElapsed(it) }
            ?: getString(R.string.stats_empty_value)
        binding.tvBestMovesValue.text = stats.bestMoves?.toString()
            ?: getString(R.string.stats_empty_value)

        val daily = DailyChallengeStorage.load(this)
        val dailyStatus = getString(
            if (daily.completedToday) R.string.stats_daily_done
            else R.string.stats_daily_not_done
        )
        binding.tvDailyStreakValue.text = getString(
            R.string.stats_daily_streak_value,
            daily.currentStreak,
            dailyStatus
        )
        binding.tvDailyBestStreakValue.text = daily.bestStreak.toString()
    }

    // Форматирует время рекорда в строку.
    private fun formatElapsed(totalSeconds: Long): String {
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60

        return if (hours > 0) {
            String.format(Locale.ROOT, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        _binding = null
    }
}
