package com.example.pixelsolitaire

import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.pixelsolitaire.databinding.ActivitySettingsBinding

class SettingsActivity : AppCompatActivity() {

    private var _binding: ActivitySettingsBinding? = null

    private val binding: ActivitySettingsBinding
        get() = _binding!!

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        _binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBack.setOnClickListener { finish() }
        binding.btnDrawMode.setOnClickListener { toggleDrawMode() }
        binding.btnResetStats.setOnClickListener { confirmResetStats() }

        render()

        val windowInsetsController =
            WindowCompat.getInsetsController(window, window.decorView)

        // Позволяет временно показать статус-бар при свайпе сверху
        windowInsetsController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

        // Скрывает только статус-бар
        windowInsetsController.hide(WindowInsetsCompat.Type.statusBars())
    }

    // Обновляет значения настроек на экране.
    private fun render() {
        val drawModeRes = if (GameSettingsStorage.loadDrawCount(this) == 3) {
            R.string.settings_draw_mode_three
        } else {
            R.string.settings_draw_mode_one
        }
        binding.btnDrawMode.text = getString(R.string.settings_draw_mode, getString(drawModeRes))
    }

    // Переключает режим раздачи карт.
    private fun toggleDrawMode() {
        val next = if (GameSettingsStorage.loadDrawCount(this) == 1) 3 else 1
        GameSettingsStorage.saveDrawCount(this, next)
        render()
    }

    // Запрашивает подтверждение перед очисткой статистики.
    private fun confirmResetStats() {
        AlertDialog.Builder(this)
            .setTitle(R.string.settings_reset_stats_title)
            .setMessage(R.string.settings_reset_stats_message)
            .setPositiveButton(R.string.settings_reset_stats_confirm) { _, _ ->
                StatsStorage.clear(this)
            }
            .setNegativeButton(R.string.settings_cancel, null)
            .show()
    }

    override fun onDestroy() {
        super.onDestroy()
        _binding = null
    }
}
