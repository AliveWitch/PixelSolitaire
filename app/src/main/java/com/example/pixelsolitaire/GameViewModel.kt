package com.example.pixelsolitaire

import androidx.lifecycle.ViewModel
import com.example.pixelsolitaire.game.GameState
import com.example.pixelsolitaire.game.SolitaireGame

class GameViewModel : ViewModel() {

    private val solitaireGame = SolitaireGame()

    // Живёт дольше Activity, поэтому переживает поворот экрана.
    var gameState: GameState? = null
    val undoStack = mutableListOf<GameState>()

    var elapsedSeconds: Long = 0L
    var isGameOver: Boolean = false

    // Флаг «Продолжить» должен быть обработан только один раз за партию.
    var continueConsumed: Boolean = false

    // Признак текущей партии как ежедневного задания.
    var isDailyChallenge: Boolean = false

    // Защита от повторной отметки выполнения задания.
    var dailyChallengeCompleted: Boolean = false

    // Сколько подсказок уже использовано в текущей партии.
    var hintsUsed: Int = 0

    fun newGame(drawCount: Int = 1, seed: Long? = null): GameState {
        val state = solitaireGame.createNewGame(drawCount, seed)
        gameState = state
        undoStack.clear()
        elapsedSeconds = 0L
        isGameOver = false
        hintsUsed = 0
        return state
    }

    fun restore(state: GameState, savedSeconds: Long) {
        gameState = state
        undoStack.clear()
        elapsedSeconds = savedSeconds
        isGameOver = false
        hintsUsed = 0
    }

    fun saveUndoState() {
        gameState?.let { undoStack.add(it) }
    }

    fun undo(): GameState? {
        if (undoStack.isEmpty()) return null

        val previous = undoStack.removeAt(undoStack.lastIndex)
        gameState = previous
        return previous
    }
}
