package com.example.pixelsolitaire

import android.content.Context

object GameSettingsStorage {

    private const val PREFS_NAME = "settings_prefs"
    private const val KEY_DRAW_COUNT = "drawCount"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // Возвращает выбранный режим раздачи из колоды.
    fun loadDrawCount(context: Context): Int {
        return prefs(context).getInt(KEY_DRAW_COUNT, 1).coerceIn(1, 3)
    }

    // Сохраняет выбранный режим раздачи из колоды.
    fun saveDrawCount(context: Context, drawCount: Int) {
        prefs(context).edit()
            .putInt(KEY_DRAW_COUNT, drawCount.coerceIn(1, 3))
            .apply()
    }
}
