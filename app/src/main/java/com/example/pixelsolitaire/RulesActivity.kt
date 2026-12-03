package com.example.pixelsolitaire

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.pixelsolitaire.databinding.ActivityRulesBinding

class RulesActivity : AppCompatActivity() {

    private var _binding: ActivityRulesBinding? = null

    private val binding: ActivityRulesBinding
        get() = _binding!!

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        _binding = ActivityRulesBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBack.setOnClickListener {
            finish()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        _binding = null
    }
}
