package com.example.pixelsolitaire

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.pixelsolitaire.databinding.ActivityAuthorBinding
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
class AuthorActivity : AppCompatActivity() {

    private var _binding: ActivityAuthorBinding? = null

    private val binding: ActivityAuthorBinding
        get() = _binding!!

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        _binding = ActivityAuthorBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBack.setOnClickListener {
            finish()
        }

        val windowInsetsController =
            WindowCompat.getInsetsController(window, window.decorView)

        // Позволяет временно показать статус-бар при свайпе сверху
        windowInsetsController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

        // Скрывает только статус-бар
        windowInsetsController.hide(WindowInsetsCompat.Type.statusBars())
    }

    override fun onDestroy() {
        super.onDestroy()
        _binding = null
    }
}
