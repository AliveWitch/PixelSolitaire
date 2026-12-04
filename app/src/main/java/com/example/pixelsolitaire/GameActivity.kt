package com.example.pixelsolitaire

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.DragEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.ViewModelProvider
import com.example.pixelsolitaire.databinding.ActivityGameBinding
import com.example.pixelsolitaire.design.PixelUi
import com.example.pixelsolitaire.design.applyEmptySlot
import com.example.pixelsolitaire.design.applySlotStyle
import com.example.pixelsolitaire.design.createCardView
import com.example.pixelsolitaire.design.renderCardFrame
import com.example.pixelsolitaire.game.GameState
import com.example.pixelsolitaire.game.SolitaireGame
import com.example.pixelsolitaire.game.Suit
import java.util.Locale
import kotlin.math.max
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
class GameActivity : AppCompatActivity() {

    private var _binding: ActivityGameBinding? = null
    // Даёт доступ к разметке
    private val binding: ActivityGameBinding
        get() = _binding!!

    private val solitaireGame = SolitaireGame()
    private lateinit var viewModel: GameViewModel

    // Возвращает текущее состояние партии
    private val gameState: GameState get() = requireNotNull(viewModel.gameState) { "Игра не инициализирована" }

    // Выбранная карта из игрового столбца
    private var selectedColumnIndex: Int? = null
    private var selectedCardIndex: Int? = null

    // Выбрана ли карта из сброса
    private var isWasteSelected = false

    // Источник текущего перетаскивания
    private data class DragSource(
        val fromWaste: Boolean,
        val columnIndex: Int = -1,
        val cardIndex: Int = -1
    )

    private val timerHandler = Handler(Looper.getMainLooper())

    private var runningSinceMillis = 0L

    // Базовая ширина карты
    private val fallbackCardWidth: Int
        get() = PixelUi.cardWidth(this)

    // Базовая высота карты
    private val fallbackCardHeight: Int
        get() = PixelUi.cardHeight(this)

    companion object {
        const val EXTRA_CONTINUE = "com.example.pixelsolitaire.extra.CONTINUE"
    }

    // Отсчитывает время каждую секунду
    private val timerRunnable = object : Runnable {
        // Обновляет время на экране
        override fun run() {
            updateTimerDisplay(currentElapsedSeconds())
            timerHandler.postDelayed(this, 1000)
        }
    }

    // Готовит экран и обработчики
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        _binding = ActivityGameBinding.inflate(layoutInflater)
        setContentView(binding.root)

        viewModel = ViewModelProvider(this)[GameViewModel::class.java]

        binding.tvStock.applySlotStyle("stock")

        binding.btnBackToMenu.setOnClickListener {
            finish()
        }

        val windowInsetsController =
            WindowCompat.getInsetsController(window, window.decorView)

        // Позволяет временно показать статус-бар при свайпе сверху
        windowInsetsController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

        // Скрывает только статус-бар
        windowInsetsController.hide(WindowInsetsCompat.Type.statusBars())

        if (viewModel.gameState == null) {
            createOrRestoreGame()
        } else { renderAfterLayout() }

        binding.tvStock.setOnClickListener {
            drawCard()
        }

        binding.tvWaste.setOnClickListener {
            if (gameState.waste.isNotEmpty()) {
                isWasteSelected = true
                selectedColumnIndex = null
                selectedCardIndex = null

                renderPiles()
                renderTableau()
            }
        }

        binding.tvFoundationSpades.setOnClickListener { onFoundationClicked(Suit.SPADES) }
        binding.tvFoundationHearts.setOnClickListener { onFoundationClicked(Suit.HEARTS) }
        binding.tvFoundationDiamonds.setOnClickListener { onFoundationClicked(Suit.DIAMONDS) }
        binding.tvFoundationClubs.setOnClickListener { onFoundationClicked(Suit.CLUBS) }
        binding.btnNewGame.setOnClickListener { startNewGame() }
        binding.btnUndo.setOnClickListener { undoMove() }
        setupDragAndDrop()
    }

    // Перетаскивание

    // Настраивает перетаскивание
    private fun setupDragAndDrop() {
        val columns = listOf(
            binding.column0,
            binding.column1,
            binding.column2,
            binding.column3,
            binding.column4,
            binding.column5,
            binding.column6
        )
        columns.forEachIndexed { index, view ->
            attachDropTarget(
                view,
                canAccept = { canDropOnColumn(it, index) }
            ) { source -> dropOnColumn(source, index) }
        }

        val foundationTargets: List<Pair<Suit, View>> = listOf(
            Suit.SPADES to binding.tvFoundationSpades,
            Suit.HEARTS to binding.tvFoundationHearts,
            Suit.DIAMONDS to binding.tvFoundationDiamonds,
            Suit.CLUBS to binding.tvFoundationClubs
        )
        foundationTargets.forEach { (suit, view) ->
            attachDropTarget(
                view,
                canAccept = { foundationMoveResult(it, suit) != null }
            ) { source -> dropOnFoundation(source, suit) }
        }
        attachDragSource(binding.tvWaste, DragSource(fromWaste = true))
    }

    // Включает перетаскивание долгим нажатием
    private fun attachDragSource(view: View, source: DragSource) {
        view.isLongClickable = true
        view.setOnLongClickListener {
            if (!canStartDrag(source)) return@setOnLongClickListener false
            val started = view.startDragAndDrop(
                null,
                View.DragShadowBuilder(view),
                source,
                0
            )
            started
        }
    }

    // Проверяет возможность перетаскивания
    private fun canStartDrag(source: DragSource): Boolean {
        if (source.fromWaste) return gameState.waste.isNotEmpty()
        return gameState.tableau.getOrNull(source.columnIndex)
            ?.getOrNull(source.cardIndex)
            ?.isFaceUp == true
    }

    // Настраивает сброс на цель
    private fun attachDropTarget(
        view: View,
        canAccept: (DragSource) -> Boolean,
        onDrop: (DragSource) -> Boolean
    ) {
        view.setOnDragListener { target, event ->
            when (event.action) {
                DragEvent.ACTION_DRAG_STARTED -> {
                    val source = event.localState as? DragSource
                    source != null && canAccept(source)
                }

                DragEvent.ACTION_DRAG_ENTERED -> {
                    showDropHighlight(target)
                    true
                }

                DragEvent.ACTION_DRAG_EXITED -> {
                    clearDropHighlight(target)
                    true
                }

                DragEvent.ACTION_DROP -> {
                    clearDropHighlight(target)
                    val source = event.localState as? DragSource ?: return@setOnDragListener false
                    onDrop(source)
                }

                DragEvent.ACTION_DRAG_ENDED -> {
                    clearDropHighlight(target)
                    true
                }

                else -> true
            }
        }
    }

    // Подсвечивает цель сброса
    private fun showDropHighlight(view: View) {
        view.foreground = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(Color.TRANSPARENT)
            setStroke(dp(2), PixelUi.gold(this@GameActivity))
        }
    }

    // Снимает подсветку цели
    private fun clearDropHighlight(view: View) {
        view.foreground = null
    }

    // Проверяет сброс в столбец
    private fun canDropOnColumn(source: DragSource, targetColumn: Int): Boolean {
        return nextStateForColumn(source, targetColumn) != null
    }

    // Сбрасывает карту в столбец
    private fun dropOnColumn(source: DragSource, targetColumn: Int): Boolean {
        val next = nextStateForColumn(source, targetColumn) ?: return false
        return commitDragMove(next)
    }

    // Готовит состояние после хода в столбец
    private fun nextStateForColumn(source: DragSource, targetColumn: Int): GameState? {
        val next = if (source.fromWaste) {
            solitaireGame.moveWasteToTableau(gameState, targetColumn)
        } else {
            solitaireGame.moveTableauCards(
                gameState,
                source.columnIndex,
                source.cardIndex,
                targetColumn
            )
        }
        return next.takeIf { it != gameState }
    }

    // Сбрасывает карту в базовую стопку
    private fun dropOnFoundation(source: DragSource, suit: Suit): Boolean {
        val next = foundationMoveResult(source, suit) ?: return false
        return commitDragMove(next)
    }

    // Проверяет ход в базовую стопку
    private fun foundationMoveResult(source: DragSource, suit: Suit): GameState? {
        val card = when {
            source.fromWaste -> gameState.waste.lastOrNull()

            else -> {
                val column = gameState.tableau.getOrNull(source.columnIndex) ?: return null
                // В базовую стопку можно только верхнюю открытую карту столбца.
                if (source.cardIndex != column.lastIndex) return null
                column.getOrNull(source.cardIndex)
            }
        } ?: return null

        if (card.suit != suit) return null

        val next = if (source.fromWaste) {
            solitaireGame.moveWasteToFoundation(gameState)
        } else {
            solitaireGame.moveTableauToFoundation(gameState, source.columnIndex)
        }
        return next.takeIf { it != gameState }
    }

    // Применяет ход после перетаскивания
    private fun commitDragMove(next: GameState): Boolean {
        saveStateForUndo()
        viewModel.gameState = next
        clearSelection()
        renderPiles()
        renderTableau()
        checkVictory()
        return true
    }

    // Берёт карту из колоды
    private fun drawCard() {
        clearSelection()

        val newState = solitaireGame.drawFromStock(gameState)

        if (newState != gameState) {
            saveStateForUndo()
            viewModel.gameState = newState
        }

        renderPiles()
        renderTableau()
    }

    // Отображает колоду, сброс и базы
    private fun renderPiles() {
        val stockCard = gameState.stock.lastOrNull()

        if (stockCard == null) {
            binding.tvStock.applySlotStyle("stock_empty")
        } else {
            binding.tvStock.applySlotStyle("stock")
        }

        val wasteCard = gameState.waste.lastOrNull()
        if (wasteCard == null) {
            binding.tvWaste.applyEmptySlot("waste")
        } else {
            val state = if (isWasteSelected) "selected" else "normal"
            binding.tvWaste.renderCardFrame(
                wasteCard,
                state,
                fallbackCardWidth,
                fallbackCardHeight
            )
        }

        binding.tvMoves.text = getString(R.string.game_moves, gameState.moves)
        renderFoundations()
    }

    // Отображает базовые стопки
    private fun renderFoundations() {
        val foundationViews = mapOf(
            Suit.SPADES to binding.tvFoundationSpades,
            Suit.HEARTS to binding.tvFoundationHearts,
            Suit.DIAMONDS to binding.tvFoundationDiamonds,
            Suit.CLUBS to binding.tvFoundationClubs
        )

        val foundationSlots = mapOf(
            Suit.SPADES to "foundation_spades",
            Suit.HEARTS to "foundation_hearts",
            Suit.DIAMONDS to "foundation_diamonds",
            Suit.CLUBS to "foundation_clubs"
        )

        for ((suit, view) in foundationViews) {
            val topCard = gameState.foundations[suit].orEmpty().lastOrNull()

            if (topCard == null) {
                view.applyEmptySlot(foundationSlots.getValue(suit))
            } else {
                view.renderCardFrame(
                    topCard,
                    "normal",
                    fallbackCardWidth,
                    fallbackCardHeight
                )
            }
        }
    }

    // Кладёт выбранную карту в базу по клику
    private fun onFoundationClicked(suit: Suit) {
        val selectedColumn = selectedColumnIndex

        val selectedCard = when {
            isWasteSelected -> {
                gameState.waste.lastOrNull()
            }

            selectedColumn != null -> {
                val column = gameState.tableau[selectedColumn]
                if (selectedCardIndex == column.lastIndex) {
                    column.lastOrNull()
                } else {
                    null
                }
            }

            else -> null
        } ?: return

        if (selectedCard.suit != suit) return

        val newState = if (isWasteSelected) {
            solitaireGame.moveWasteToFoundation(gameState)
        } else {
            val columnIndex = selectedColumn ?: return
            solitaireGame.moveTableauToFoundation(gameState, columnIndex)
        }

        if (newState != gameState) {
            saveStateForUndo()
            viewModel.gameState = newState

            clearSelection()
            renderPiles()
            renderTableau()

            checkVictory()
        }
    }

    // Отображает столбцы
    private fun renderTableau() {
        val columns = listOf(
            binding.column0,
            binding.column1,
            binding.column2,
            binding.column3,
            binding.column4,
            binding.column5,
            binding.column6
        )

        val baseCardWidth = PixelUi.cardWidth(this)
        val baseCardHeight = PixelUi.cardHeight(this)
        val faceUpOverlap = max(PixelUi.faceUpOffset(this), PixelUi.minVisibleCorner(this))
        val faceDownOverlap = PixelUi.faceDownOffset(this)

        for (columnIndex in columns.indices) {
            val columnView = columns[columnIndex]
            columnView.removeAllViews()
            columnView.clipChildren = false
            columnView.setOnClickListener {
                onEmptyColumnClicked(columnIndex)
            }

            val cards = gameState.tableau[columnIndex]

            val availableWidth = (columnView.width - dp(4)).coerceAtLeast(dp(30))
            val cardWidth = minOf(availableWidth, baseCardWidth)
            val cardHeight = if (baseCardWidth > 0) {
                (cardWidth.toFloat() * baseCardHeight.toFloat() / baseCardWidth.toFloat()).toInt()
            } else {
                fallbackCardHeight
            }
            val sizeScale = if (baseCardWidth > 0) {
                cardWidth.toFloat() / baseCardWidth.toFloat()
            } else {
                1f
            }

            if (cards.isEmpty()) {
                val emptySlot = FrameLayout(this)
                emptySlot.applyEmptySlot("tableau_empty")
                emptySlot.setOnClickListener {
                    onEmptyColumnClicked(columnIndex)
                }
                columnView.addView(
                    emptySlot,
                    LinearLayout.LayoutParams(cardWidth, cardHeight.coerceAtLeast(1))
                )
            }

            for ((cardIndex, card) in cards.withIndex()) {
                val isSelected =
                    selectedColumnIndex == columnIndex &&
                            selectedCardIndex != null &&
                            cardIndex >= selectedCardIndex!!

                val stateName = when {
                    !card.isFaceUp -> "facedown"
                    isSelected -> "selected"
                    else -> "normal"
                }

                val cardView = createCardView(
                    context = this,
                    card = card,
                    stateName = stateName,
                    widthPx = cardWidth,
                    heightPx = cardHeight.coerceAtLeast(1),
                    sizeScale = sizeScale
                )

                if (card.isFaceUp) {
                    cardView.setOnClickListener {
                        onTableauCardClicked(columnIndex, cardIndex)
                    }
                    attachDragSource(
                        cardView,
                        DragSource(
                            fromWaste = false,
                            columnIndex = columnIndex,
                            cardIndex = cardIndex
                        )
                    )
                }

                val params = LinearLayout.LayoutParams(cardWidth, cardHeight.coerceAtLeast(1))
                if (columnView.childCount > 0) {
                    params.topMargin = -if (card.isFaceUp) faceUpOverlap else faceDownOverlap
                }

                columnView.addView(cardView, params)
            }
        }

        binding.tvMoves.text = getString(R.string.game_moves, gameState.moves)
    }

    // Обрабатывает клик по пустому столбцу
    private fun onEmptyColumnClicked(columnIndex: Int) {
        if (isWasteSelected) {
            moveWasteToTableau(columnIndex)
        } else if (
            selectedColumnIndex != null &&
            selectedColumnIndex != columnIndex
        ) {
            moveSelectedCardsToColumn(columnIndex)
        }
    }

    // Перемещает карту из сброса в столбец
    private fun moveWasteToTableau(columnIndex: Int) {
        val newState = solitaireGame.moveWasteToTableau(
            gameState,
            columnIndex
        )

        if (newState != gameState) {
            saveStateForUndo()
            viewModel.gameState = newState
        }

        clearSelection()
        renderPiles()
        renderTableau()
    }

    // Обрабатывает клик по карте столбца
    private fun onTableauCardClicked(
        columnIndex: Int,
        cardIndex: Int
    ) {
        if (isWasteSelected) {
            moveWasteToTableau(columnIndex)
            return
        }

        val sourceColumn = selectedColumnIndex

        if (sourceColumn != null && sourceColumn != columnIndex) {
            moveSelectedCardsToColumn(columnIndex)
            return
        }

        // Выбираем карту и всю последовательность под ней
        selectedColumnIndex = columnIndex
        selectedCardIndex = cardIndex
        isWasteSelected = false

        renderTableau()
    }

    // Перемещает выбранные карты в столбец
    private fun moveSelectedCardsToColumn(targetColumn: Int) {
        val sourceColumn = selectedColumnIndex ?: return
        val sourceCard = selectedCardIndex ?: return

        if (sourceColumn == targetColumn) return

        val newState = solitaireGame.moveTableauCards(
            gameState,
            sourceColumn,
            sourceCard,
            targetColumn
        )

        if (newState != gameState) {
            saveStateForUndo()
            viewModel.gameState = newState
        }

        clearSelection()
        renderPiles()
        renderTableau()
    }

    // Сбрасывает выделение
    private fun clearSelection() {
        selectedColumnIndex = null
        selectedCardIndex = null
        isWasteSelected = false
    }

    // Переводит dp в пиксели
    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    // Перерисовывает стол после разметки
    private fun renderAfterLayout() {
        binding.tableauContainer.post {
            renderPiles()
            renderTableau()
        }
    }

    // Создаёт или восстанавливает партию
    private fun createOrRestoreGame() {
        clearSelection()
        stopTimer()

        val shouldContinue = !viewModel.continueConsumed &&
                intent.getBooleanExtra(EXTRA_CONTINUE, false)
        viewModel.continueConsumed = true

        if (shouldContinue) {
            val savedGame = GameSaveStorage.load(this)
            if (savedGame != null) {
                viewModel.restore(savedGame.first, savedGame.second)
            } else {
                viewModel.newGame()
            }
        } else {
            viewModel.newGame()
        }

        renderAfterLayout()
    }

    // Начинает новую партию
    private fun startNewGame() {
        createOrRestoreGame()
        startTimer()
    }

    // Сохраняет состояние для отмены
    private fun saveStateForUndo() {
        viewModel.saveUndoState()
    }

    // Отменяет последний ход
    private fun undoMove() {
        if (viewModel.undo() == null) return

        clearSelection()
        renderPiles()
        renderTableau()
    }

    // Проверяет победу и показывает диалог
    private fun checkVictory() {
        if (!gameState.isWon) return

        viewModel.isGameOver = true
        stopTimer()
        GameSaveStorage.clear(this)

        val finalTime = formatElapsed(viewModel.elapsedSeconds)

        AlertDialog.Builder(this)
            .setTitle(R.string.victory_title)
            .setMessage(
                getString(
                    R.string.victory_message,
                    gameState.moves,
                    finalTime
                )
            )
            .setCancelable(false)
            .setPositiveButton(R.string.victory_new_game) { _, _ ->
                startNewGame()
            }
            .setNegativeButton(R.string.victory_back_to_menu) { _, _ ->
                finish()
            }
            .show()
    }

    // Возвращает время в секундах
    private fun currentElapsedSeconds(): Long {
        if (runningSinceMillis == 0L) return viewModel.elapsedSeconds

        val delta = (SystemClock.elapsedRealtime() - runningSinceMillis) / 1000
        return viewModel.elapsedSeconds + delta
    }

    // Форматирует время в строку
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

    // Обновляет текст таймера
    private fun updateTimerDisplay(totalSeconds: Long) {
        val parts = formatElapsed(totalSeconds).split(":")
        val minutes = if (parts.size == 3) {
            parts[0].toInt() * 60 + parts[1].toInt()
        } else {
            parts[0].toInt()
        }
        val seconds = parts.last().toInt()
        binding.tvTimer.text = getString(R.string.game_timer, minutes, seconds)
    }

    // Запускает таймер
    private fun startTimer() {
        if (viewModel.isGameOver || runningSinceMillis != 0L) return

        timerHandler.removeCallbacks(timerRunnable)
        runningSinceMillis = SystemClock.elapsedRealtime()
        updateTimerDisplay(currentElapsedSeconds())
        timerHandler.post(timerRunnable)
    }

    // Останавливает таймер
    private fun stopTimer() {
        if (runningSinceMillis != 0L) {
            viewModel.elapsedSeconds +=
                    (SystemClock.elapsedRealtime() - runningSinceMillis) / 1000
            runningSinceMillis = 0L
        }
        timerHandler.removeCallbacks(timerRunnable)
    }

    // Возобновляет таймер
    override fun onResume() {
        super.onResume()
        startTimer()
    }

    // Останавливает таймер и сохраняет партию
    override fun onPause() {
        stopTimer()

        if (viewModel.gameState != null && !viewModel.isGameOver) {
            GameSaveStorage.save(this, gameState, viewModel.elapsedSeconds)
        }

        super.onPause()
    }

    // Очищает таймер при выходе
    override fun onDestroy() {
        stopTimer()

        super.onDestroy()
        _binding = null
    }
}
