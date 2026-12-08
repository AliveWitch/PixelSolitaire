package com.example.pixelsolitaire

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.pixelsolitaire.databinding.ActivityMainBinding
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
class MainActivity : AppCompatActivity() {

    companion object {
        // Публичная страница с политикой конфиденциальности.
        private const val PRIVACY_URL =
            "https://alivewitch.github.io/PixelSolitaire/privacy.html"
    }

    // Backing property
    private var _binding: ActivityMainBinding? = null

    private val binding: ActivityMainBinding
        get() = _binding!!

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        _binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        updateContinueButton()
        updateDrawModeLabel()
        updateDailyChallengeLabel()
        setupListeners()

        val windowInsetsController =
            WindowCompat.getInsetsController(window, window.decorView)

        // Позволяет временно показать статус-бар при свайпе сверху
        windowInsetsController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

        // Скрывает только статус-бар
        windowInsetsController.hide(WindowInsetsCompat.Type.statusBars())
    }

    private fun updateContinueButton() {
        val hasSavedGame = GameSaveStorage.hasSavedGame(this)
        binding.btnContinue.isEnabled = hasSavedGame
        binding.btnContinue.alpha = if (hasSavedGame) 1f else 0.54f
    }

    private fun setupListeners() {

        binding.btnNewGame.setOnClickListener {
            val intent = Intent(this, GameActivity::class.java)
            startActivity(intent)
        }

        binding.btnContinue.setOnClickListener {
            val intent = Intent(this, GameActivity::class.java)
            intent.putExtra(GameActivity.EXTRA_CONTINUE, true)
            startActivity(intent)
        }

        binding.btnDaily.setOnClickListener {
            val intent = Intent(this, GameActivity::class.java)
            intent.putExtra(GameActivity.EXTRA_DAILY, true)
            startActivity(intent)
        }

        binding.btnRules.setOnClickListener {
            val intent = Intent(this, RulesActivity::class.java)
            startActivity(intent)
        }

        binding.btnStats.setOnClickListener {
            val intent = Intent(this, StatsActivity::class.java)
            startActivity(intent)
        }

        binding.btnSettings.setOnClickListener {
            val intent = Intent(this, SettingsActivity::class.java)
            startActivity(intent)
        }

        binding.tvDrawMode.setOnClickListener { toggleDrawMode() }
        binding.tvPrivacyPolicy.setOnClickListener { openPrivacyPolicy() }
    }

    // Переключает режим раздачи карт для новой партии.
    private fun toggleDrawMode() {
        val next = if (GameSettingsStorage.loadDrawCount(this) == 1) 3 else 1
        GameSettingsStorage.saveDrawCount(this, next)
        updateDrawModeLabel()
    }

    // Показывает текущий режим раздачи карт.
    private fun updateDrawModeLabel() {
        val textRes = if (GameSettingsStorage.loadDrawCount(this) == 3) {
            R.string.draw_mode_three
        } else {
            R.string.draw_mode_one
        }
        binding.tvDrawMode.setText(textRes)
    }

    // Показывает состояние ежедневного задания и серию.
    private fun updateDailyChallengeLabel() {
        val status = DailyChallengeStorage.load(this)
        val text = when {
            status.completedToday -> getString(R.string.daily_challenge_done)
            status.currentStreak > 0 -> getString(
                R.string.daily_challenge_streak,
                status.currentStreak
            )
            else -> getString(R.string.daily_challenge)
        }
        binding.btnDaily.text = text
    }

    // Открывает политику конфиденциальности в браузере.
    private fun openPrivacyPolicy() {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL))

        runCatching { startActivity(intent) }.onFailure {
            Toast.makeText(this, R.string.privacy_open_error, Toast.LENGTH_LONG).show()
        }
    }

    override fun onResume() {
        super.onResume()
        if (_binding != null) {
            updateContinueButton()
            updateDrawModeLabel()
            updateDailyChallengeLabel()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        _binding = null
    }
}
