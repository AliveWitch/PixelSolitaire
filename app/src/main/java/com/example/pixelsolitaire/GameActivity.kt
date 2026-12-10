package com.example.pixelsolitaire

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.DragEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.lifecycle.ViewModelProvider
import com.example.pixelsolitaire.ads.InterstitialAdController
import com.example.pixelsolitaire.ads.RewardedAdController
import com.example.pixelsolitaire.databinding.ActivityGameBinding
import com.example.pixelsolitaire.design.PixelUi
import com.example.pixelsolitaire.design.applyEmptySlot
import com.example.pixelsolitaire.design.applySlotStyle
import com.example.pixelsolitaire.design.createCardView
import com.example.pixelsolitaire.design.renderCardFrame
import com.example.pixelsolitaire.design.renderWasteCards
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
    private lateinit var interstitialAds: InterstitialAdController
    private lateinit var rewardedAds: RewardedAdController

    // Возвращает текущее состояние партии
    private val gameState: GameState get() = requireNotNull(viewModel.gameState) { "Игра не инициализирована" }

    // Выбранная карта из игрового столбца
    private var selectedColumnIndex: Int? = null
    private var selectedCardIndex: Int? = null

    // Выбрана ли карта из сброса
    private var isWasteSelected = false

    // Подсвеченный столбец-получатель для подсказки.
    private var hintDestinationColumn: Int? = null

    // Подсвеченная базовая стопка для подсказки.
    private var hintDestinationSuit: Suit? = null

    // Окно тупика показывается один раз до следующего действия игрока.
    private var lossDialogShown = false

    // Защита от повторного запроса подсказки, пока грузится реклама.
    private var isHintPending = false

    // Источник текущего перетаскивания
    private data class DragSource(
        val fromWaste: Boolean,
        val columnIndex: Int = -1,
        val cardIndex: Int = -1
    )

    // Подсказка одного возможного хода.
    private data class HintMove(
        val fromWaste: Boolean = false,
        val fromColumn: Int = -1,
        val cardIndex: Int = -1,
        val toFoundationSuit: Suit? = null,
        val toColumn: Int = -1,
        val drawStock: Boolean = false,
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

        // Флаг для запуска ежедневного задания.
        const val EXTRA_DAILY = "com.example.pixelsolitaire.extra.DAILY"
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
        interstitialAds = InterstitialAdController(this)
        interstitialAds.preload()
        rewardedAds = RewardedAdController(this)
        rewardedAds.preload()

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
        binding.btnNewGame.setOnClickListener { startNewGameWithAd() }
        binding.btnUndo.setOnClickListener { undoMove() }
        binding.btnHint.setOnClickListener { showHint() }
        binding.btnAutoCollect.setOnClickListener { autoCollectToFoundations() }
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
        checkGameEnd()
        return true
    }

    // Берёт карту из колоды
    private fun drawCard() {
        clearSelection()

        val newState = solitaireGame.drawFromStock(gameState)
        val moved = newState != gameState

        if (moved) {
            saveStateForUndo()
            viewModel.gameState = newState
        }

        renderPiles()
        renderTableau()

        if (moved) {
            checkGameEnd()
        }
    }

    // Собирает все возможные карты в базовые стопки.
    private fun autoCollectToFoundations() {
        if (!canAutoCollect()) return

        var result = gameState
        while (true) {
            val next = findFoundationCollectMove(result) ?: break
            result = next
        }

        if (result == gameState) return

        saveStateForUndo()
        viewModel.gameState = result
        clearSelection()
        renderPiles()
        renderTableau()
        checkGameEnd()
    }

    // Проверяет, доступен ли автосбор.
    private fun canAutoCollect(): Boolean {
        if (gameState.stock.isNotEmpty()) return false
        if (gameState.tableau.any { column -> column.any { !it.isFaceUp } }) return false
        return findFoundationCollectMove(gameState) != null
    }

    // Находит один ход в базовую стопку для автосбора.
    private fun findFoundationCollectMove(state: GameState): GameState? {
        if (state.waste.isNotEmpty()) {
            val next = solitaireGame.moveWasteToFoundation(state)
            if (next != state) return next
        }

        for (columnIndex in state.tableau.indices) {
            val column = state.tableau[columnIndex]
            if (column.isEmpty() || !column.last().isFaceUp) continue
            val next = solitaireGame.moveTableauToFoundation(state, columnIndex)
            if (next != state) return next
        }

        return null
    }

    // Проверяет победу и тупик после изменения партии.
    private fun checkGameEnd() {
        checkVictory()
        if (!viewModel.isGameOver) {
            checkDeadEnd()
        }
    }

    // Проверяет, остались ли у игрока доступные ходы.
    private fun hasAnyMove(state: GameState): Boolean {
        for (columnIndex in state.tableau.indices) {
            val column = state.tableau[columnIndex]
            if (column.isEmpty()) continue

            val lastIndex = column.lastIndex
            val lastCard = column[lastIndex]
            if (lastCard.isFaceUp &&
                solitaireGame.moveTableauToFoundation(state, columnIndex) != state
            ) {
                return true
            }

            val firstFaceUp = column.indexOfFirst { it.isFaceUp }
            if (firstFaceUp == -1) continue

            for (cardIndex in firstFaceUp..lastIndex) {
                for (toColumn in state.tableau.indices) {
                    if (toColumn == columnIndex) continue
                    if (solitaireGame.moveTableauCards(
                            state,
                            columnIndex,
                            cardIndex,
                            toColumn
                        ) != state
                    ) {
                        return true
                    }
                }
            }
        }

        if (state.waste.isNotEmpty()) {
            if (solitaireGame.moveWasteToFoundation(state) != state) return true

            for (toColumn in state.tableau.indices) {
                if (solitaireGame.moveWasteToTableau(state, toColumn) != state) {
                    return true
                }
            }
        }

        return false
    }

    // Проверяет, закончились ли ходы с учётом полного круга колоды.
    private fun isDeadEnd(state: GameState): Boolean {
        if (state.stock.isNotEmpty()) return false
        if (hasAnyMove(state)) return false

        var simulated = state
        repeat(60) {
            val next = solitaireGame.drawFromStock(simulated)
            if (next == simulated) return true
            simulated = next
            if (hasAnyMove(simulated)) return false
        }

        return true
    }

    // Показывает сообщение о тупике.
    private fun checkDeadEnd() {
        if (lossDialogShown || !isDeadEnd(gameState)) return

        lossDialogShown = true
        val dialog = Dialog(this)
        dialog.setContentView(R.layout.dialog_dead_end)
        dialog.setCancelable(true)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        dialog.findViewById<View>(R.id.btnDeadEndContinue).setOnClickListener {
            dialog.dismiss()
        }
        dialog.findViewById<View>(R.id.btnDeadEndNewGame).setOnClickListener {
            dialog.dismiss()
            lossDialogShown = false
            startNewGameWithAd()
        }
        dialog.setOnDismissListener {
            lossDialogShown = false
        }

        dialog.show()
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.9f).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    // Отображает колоду, сброс и базы
    private fun renderPiles() {
        val stockCard = gameState.stock.lastOrNull()
        binding.tvStock.foreground = null

        if (stockCard == null) {
            binding.tvStock.applySlotStyle("stock_empty")
        } else {
            binding.tvStock.applySlotStyle("stock")
        }

        renderWaste()

        binding.tvMoves.text = getString(R.string.game_moves, gameState.moves)
        renderFoundations()
    }

    // Отображает сброс: в режиме «по 3 карты» карты лежат веером.
    private fun renderWaste() {
        val visibleCount = minOf(gameState.waste.size, gameState.drawCount.coerceIn(1, 3))
            .coerceAtLeast(1)
        val fanOffset = dp(14)
        val wasteWidth = fallbackCardWidth + fanOffset * (visibleCount - 1)

        val params = binding.tvWaste.layoutParams
        if (params.width != wasteWidth) {
            params.width = wasteWidth
            binding.tvWaste.layoutParams = params
        }

        if (gameState.waste.isEmpty()) {
            binding.tvWaste.applyEmptySlot("waste")
            return
        }

        val state = if (isWasteSelected) "selected" else "normal"
        binding.tvWaste.renderWasteCards(
            cards = gameState.waste,
            visibleCount = visibleCount,
            stateName = state,
            cardWidthPx = fallbackCardWidth,
            cardHeightPx = fallbackCardHeight,
            fanOffsetPx = fanOffset
        )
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
            val isHintTarget = hintDestinationSuit == suit

            if (topCard == null) {
                view.applyEmptySlot(foundationSlots.getValue(suit))
                if (isHintTarget) {
                    view.foreground = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        setStroke(dp(2), PixelUi.gold(this@GameActivity))
                        setColor(Color.TRANSPARENT)
                    }
                } else {
                    view.foreground = null
                }
            } else {
                view.foreground = null
                view.renderCardFrame(
                    topCard,
                    if (isHintTarget) "selected" else "normal",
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

            checkGameEnd()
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
                if (hintDestinationColumn == columnIndex) {
                    emptySlot.foreground = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        setStroke(dp(2), PixelUi.gold(this@GameActivity))
                        setColor(Color.TRANSPARENT)
                    }
                }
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

                val isHintTarget = hintDestinationColumn == columnIndex && cardIndex == cards.lastIndex
                val stateName = when {
                    !card.isFaceUp -> "facedown"
                    isSelected -> "selected"
                    isHintTarget -> "selected"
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
        binding.btnAutoCollect.visibility =
            if (canAutoCollect()) View.VISIBLE else View.GONE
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
        val moved = newState != gameState

        if (moved) {
            saveStateForUndo()
            viewModel.gameState = newState
        }

        clearSelection()
        renderPiles()
        renderTableau()

        if (moved) {
            checkGameEnd()
        }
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
        val moved = newState != gameState

        if (moved) {
            saveStateForUndo()
            viewModel.gameState = newState
        }

        clearSelection()
        renderPiles()
        renderTableau()

        if (moved) {
            checkGameEnd()
        }
    }

    // Сбрасывает выделение
    private fun clearSelection() {
        selectedColumnIndex = null
        selectedCardIndex = null
        isWasteSelected = false
        hintDestinationColumn = null
        hintDestinationSuit = null
    }

    // Показывает подсказку: первая в партии бесплатно, следующие — за рекламу.
    private fun showHint() {
        if (isHintPending) return

        val hint = findHint()
        if (hint == null) {
            android.widget.Toast.makeText(this, R.string.hint_no_moves, android.widget.Toast.LENGTH_SHORT).show()
            return
        }

        if (viewModel.hintsUsed == 0) {
            viewModel.hintsUsed++
            applyHint(hint)
            return
        }

        isHintPending = true
        rewardedAds.show { granted ->
            isHintPending = false
            if (isFinishing || isDestroyed) return@show
            if (granted) {
                viewModel.hintsUsed++
                applyHint(hint)
            } else {
                // Показ прерван: подсказка не выдаётся, но следующая попытка снова доступна.
                android.widget.Toast.makeText(
                    this,
                    R.string.hint_ad_cancelled,
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    // Подсвечивает найденный ход.
    private fun applyHint(hint: HintMove) {
        clearSelection()
        if (hint.drawStock) {
            highlightStock()
            return
        }

        if (hint.fromWaste) {
            isWasteSelected = true
        } else {
            selectedColumnIndex = hint.fromColumn
            selectedCardIndex = hint.cardIndex
        }
        hintDestinationColumn = hint.toColumn.takeIf { it >= 0 }
        hintDestinationSuit = hint.toFoundationSuit

        renderPiles()
        renderTableau()
    }

    // Подсвечивает колоду как подсказку.
    private fun highlightStock() {
        renderPiles()
        renderTableau()
        binding.tvStock.foreground = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setStroke(dp(2), PixelUi.gold(this@GameActivity))
            setColor(Color.TRANSPARENT)
        }
        binding.tvStock.postDelayed({
            if (_binding != null) binding.tvStock.foreground = null
        }, 900)
    }

    // Ищет доступный ход для подсказки.
    private fun findHint(): HintMove? {
        // Сначала проверяем перенос в базовые стопки.
        for (columnIndex in gameState.tableau.indices) {
            val column = gameState.tableau[columnIndex]
            if (column.isEmpty()) continue
            val cardIndex = column.lastIndex
            val card = column[cardIndex]
            if (!card.isFaceUp) continue
            if (solitaireGame.moveTableauToFoundation(gameState, columnIndex) != gameState) {
                return HintMove(fromColumn = columnIndex, cardIndex = cardIndex, toFoundationSuit = card.suit)
            }
        }
        if (gameState.waste.isNotEmpty()) {
            val wasteCard = gameState.waste.last()
            if (solitaireGame.moveWasteToFoundation(gameState) != gameState) {
                return HintMove(fromWaste = true, toFoundationSuit = wasteCard.suit)
            }
        }

        // Затем ищем переносы между столбцами.
        for (fromColumn in gameState.tableau.indices) {
            val column = gameState.tableau[fromColumn]
            val firstFaceUp = column.indexOfFirst { it.isFaceUp }
            if (firstFaceUp == -1) continue

            for (cardIndex in firstFaceUp..column.lastIndex) {
                val card = column[cardIndex]
                for (toColumn in gameState.tableau.indices) {
                    if (toColumn == fromColumn) continue
                    val destination = gameState.tableau[toColumn]
                    // Не предлагаем бессмысленный перенос короля из столбца, где он уже сверху.
                    if (destination.isEmpty() && card.rank == 13 && cardIndex == 0) continue
                    if (solitaireGame.moveTableauCards(gameState, fromColumn, cardIndex, toColumn) != gameState) {
                        return HintMove(fromColumn = fromColumn, cardIndex = cardIndex, toColumn = toColumn)
                    }
                }
            }
        }

        // Затем карта из сброса на столбец.
        if (gameState.waste.isNotEmpty()) {
            for (toColumn in gameState.tableau.indices) {
                if (solitaireGame.moveWasteToTableau(gameState, toColumn) != gameState) {
                    return HintMove(fromWaste = true, toColumn = toColumn)
                }
            }
        }

        // Если ходов на поле нет, но можно взять/перелистать колоду.
        if (gameState.stock.isNotEmpty() || gameState.waste.isNotEmpty()) {
            return HintMove(drawStock = true)
        }

        return null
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
    private fun createOrRestoreGame(forceNew: Boolean = false) {
        clearSelection()
        stopTimer()

        val isDailyIntent = intent.getBooleanExtra(EXTRA_DAILY, false)
        val shouldContinue = !viewModel.continueConsumed &&
                intent.getBooleanExtra(EXTRA_CONTINUE, false)
        val shouldStartDaily = !viewModel.continueConsumed && isDailyIntent
        viewModel.continueConsumed = true

        // При повороте экрана сохраняем текущую партию из ViewModel.
        if (!forceNew && viewModel.gameState != null && !shouldContinue && !shouldStartDaily) {
            renderAfterLayout()
            return
        }

        var startedFreshGame = false
        if (shouldStartDaily) {
            if (viewModel.gameState != null && !viewModel.isGameOver) {
                StatsStorage.resetWinStreak(this)
            }
            viewModel.newGame(GameSettingsStorage.loadDrawCount(this), DailyChallengeStorage.todaySeed())
            viewModel.isDailyChallenge = true
            viewModel.dailyChallengeCompleted = false
            startedFreshGame = true
        } else if (shouldContinue) {
            val savedGame = GameSaveStorage.load(this)
            if (savedGame != null) {
                viewModel.restore(savedGame.first, savedGame.second)
            } else {
                viewModel.newGame(GameSettingsStorage.loadDrawCount(this))
                startedFreshGame = true
            }
            viewModel.isDailyChallenge = false
            viewModel.dailyChallengeCompleted = false
        } else {
            // Незавершённая партия прерывается новой раздачей — серия побед сбрасывается.
            if (viewModel.gameState != null && !viewModel.isGameOver) {
                StatsStorage.resetWinStreak(this)
            }
            viewModel.newGame(GameSettingsStorage.loadDrawCount(this))
            viewModel.isDailyChallenge = false
            viewModel.dailyChallengeCompleted = false
            startedFreshGame = true
        }

        if (startedFreshGame) {
            StatsStorage.recordGameStarted(this)
        }

        renderAfterLayout()
    }

    // Начинает новую партию
    private fun startNewGame() {
        createOrRestoreGame(forceNew = true)
        startTimer()
    }

    // Показывает рекламу между партиями и запускает новую раздачу.
    private fun startNewGameWithAd() {
        stopTimer()
        interstitialAds.showBetweenGames {
            if (isFinishing || isDestroyed) return@showBetweenGames
            startNewGame()
        }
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
        if (!gameState.isWon || viewModel.isGameOver) return

        viewModel.isGameOver = true
        stopTimer()
        // Ежедневная партия не сохраняется и не затирает обычное сохранение.
        if (!viewModel.isDailyChallenge) {
            GameSaveStorage.clear(this)
        }
        StatsStorage.recordWin(this, gameState.moves, viewModel.elapsedSeconds)

        val finalTime = formatElapsed(viewModel.elapsedSeconds)
        var dailyStreak: Int? = null

        if (viewModel.isDailyChallenge && !viewModel.dailyChallengeCompleted) {
            dailyStreak = DailyChallengeStorage.recordCompletion(this).currentStreak
            viewModel.dailyChallengeCompleted = true
        }

        val dialog = Dialog(this)
        dialog.setContentView(R.layout.dialog_victory)
        dialog.setCancelable(false)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        dialog.findViewById<TextView>(R.id.tvVictoryMoves).text =
            gameState.moves.toString()
        dialog.findViewById<TextView>(R.id.tvVictoryTime).text = finalTime

        val dailyView = dialog.findViewById<TextView>(R.id.tvVictoryDaily)
        if (dailyStreak == null) {
            dailyView.visibility = View.GONE
        } else {
            dailyView.visibility = View.VISIBLE
            dailyView.text = getString(R.string.daily_victory_message, dailyStreak)
        }

        dialog.findViewById<View>(R.id.btnVictoryNewGame).setOnClickListener {
            dialog.dismiss()
            interstitialAds.showBetweenGames {
                if (isFinishing || isDestroyed) return@showBetweenGames
                startNewGame()
            }
        }
        dialog.findViewById<View>(R.id.btnVictoryMenu).setOnClickListener {
            dialog.dismiss()
            finish()
        }

        dialog.show()
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.88f).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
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

        // Ежедневную партию не сохраняем: она проходится за один заход.
        if (viewModel.gameState != null &&
            !viewModel.isGameOver &&
            !viewModel.isDailyChallenge
        ) {
            GameSaveStorage.save(this, gameState, viewModel.elapsedSeconds)
        }

        super.onPause()
    }

    // Очищает таймер при выходе
    override fun onDestroy() {
        stopTimer()
        if (::interstitialAds.isInitialized) {
            interstitialAds.destroy()
        }
        if (::rewardedAds.isInitialized) {
            rewardedAds.destroy()
        }

        super.onDestroy()
        _binding = null
    }
}
