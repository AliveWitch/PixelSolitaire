package com.example.pixelsolitaire

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.pixelsolitaire.databinding.ActivityMainBinding
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
class MainActivity : AppCompatActivity() {

    // Backing property
    private var _binding: ActivityMainBinding? = null

    private val binding: ActivityMainBinding
        get() = _binding!!

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        _binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        updateContinueButton()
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

        binding.btnRules.setOnClickListener {
            val intent = Intent(this, RulesActivity::class.java)
            startActivity(intent)
        }

        binding.btnAuthor.setOnClickListener {
            val intent = Intent(this, AuthorActivity::class.java)
            startActivity(intent)
        }
    }

    override fun onResume() {
        super.onResume()
        if (_binding != null) {
            updateContinueButton()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        _binding = null
    }
}
