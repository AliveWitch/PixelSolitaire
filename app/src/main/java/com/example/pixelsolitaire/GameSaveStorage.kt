package com.example.pixelsolitaire

import android.content.Context
import com.example.pixelsolitaire.game.GameState
import com.example.pixelsolitaire.game.GameStateSerializer

object GameSaveStorage {

    private const val PREFS_NAME = "game_prefs"
    private const val KEY_STATE = "state"
    private const val KEY_ELAPSED_SECONDS = "elapsedSeconds"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun hasSavedGame(context: Context): Boolean =
        prefs(context).contains(KEY_STATE)

    fun save(context: Context, state: GameState, elapsedSeconds: Long) {
        prefs(context).edit()
            .putString(KEY_STATE, GameStateSerializer.serialize(state))
            .putLong(KEY_ELAPSED_SECONDS, elapsedSeconds)
            .apply()
    }

    fun load(context: Context): Pair<GameState, Long>? {
        val preferences = prefs(context)
        val data = preferences.getString(KEY_STATE, null) ?: return null

        return try {
            val state = GameStateSerializer.deserialize(data)
            val elapsedSeconds = preferences
                .getLong(KEY_ELAPSED_SECONDS, 0L)
                .coerceAtLeast(0L)
            state to elapsedSeconds
        } catch (e: Exception) {
            clear(context)
            null
        }
    }

    fun clear(context: Context) {
        prefs(context).edit()
            .remove(KEY_STATE)
            .remove(KEY_ELAPSED_SECONDS)
            .apply()
    }
}
