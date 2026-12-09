package com.example.pixelsolitaire.design

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.example.pixelsolitaire.R
import com.example.pixelsolitaire.game.Card
import com.example.pixelsolitaire.game.Suit
import java.util.Locale

object PixelUi {

    // ширина карты в пикселях
    fun cardWidth(context: Context): Int = dimension(context, R.dimen.card_width)

    // высота карты в пикселях
    fun cardHeight(context: Context): Int = dimension(context, R.dimen.card_height)

    // перекрытие открытых карт в столбце
    fun faceUpOffset(context: Context): Int =
        dimension(context, R.dimen.tableau_face_up_offset)

    // перекрытие закрытых карт в столбце
    fun faceDownOffset(context: Context): Int =
        dimension(context, R.dimen.tableau_face_down_offset)

    // минимальный видимый уголок карты
    fun minVisibleCorner(context: Context): Int =
        dimension(context, R.dimen.min_visible_corner)

    // цвет золота
    fun gold(context: Context): Int = color(context, R.color.gold)

    // размер из ресурсов в пикселях
    internal fun dimension(context: Context, id: Int): Int =
        context.resources.getDimensionPixelSize(id)

    // цвет из ресурсов
    internal fun color(context: Context, id: Int): Int =
        ContextCompat.getColor(context, id)

    // dp в пиксели
    internal fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()

    // копия drawable из ресурсов
    internal fun drawable(context: Context, id: Int): Drawable? =
        ContextCompat.getDrawable(context, id)?.mutate()

    // прямоугольник с фоном и рамкой
    internal fun shape(
        background: Int,
        border: Int,
        borderWidth: Int,
        radius: Int = 0
    ): GradientDrawable = GradientDrawable().apply {
        setColor(background)
        if (borderWidth > 0 && border != Color.TRANSPARENT) {
            setStroke(borderWidth, border)
        }
        cornerRadius = radius.toFloat()
    }

    // параметры на всё доступное место
    internal fun matchParent(): FrameLayout.LayoutParams = FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.MATCH_PARENT,
        FrameLayout.LayoutParams.MATCH_PARENT
    )
}

// оформление слота колоды и пустых слотов
fun TextView.applySlotStyle(slotName: String) {
    setCompoundDrawables(null, null, null, null)
    compoundDrawablePadding = 0

    when (slotName) {
        "stock" -> {
            background = PixelUi.drawable(context, R.drawable.deck_pixel)
            text = ""
        }
        "stock_empty" -> {
            val slotBackground = PixelUi.shape(
                background = PixelUi.color(context, R.color.bg_felt),
                border = PixelUi.color(context, R.color.gold),
                borderWidth = PixelUi.dimension(context, R.dimen.slot_border_width)
            )
            val reset = PixelUi.drawable(context, R.drawable.reset_icon)
            reset?.setTint(PixelUi.color(context, R.color.gold))
            val size = PixelUi.dp(context, 24)
            reset?.setBounds(0, 0, size, size)
            background = if (reset != null) {
                LayerDrawable(arrayOf(slotBackground, reset)).apply {
                    setLayerGravity(1, Gravity.CENTER)
                    setLayerSize(1, size, size)
                }
            } else {
                slotBackground
            }
            gravity = Gravity.CENTER
            text = ""
        }
        else -> {
            background = PixelUi.shape(
                background = PixelUi.color(context, R.color.slot_bg),
                border = PixelUi.color(context, R.color.gold),
                borderWidth = PixelUi.dimension(context, R.dimen.slot_border_width)
            )
            text = ""
        }
    }
}

// оформление пустого слота
fun FrameLayout.applyEmptySlot(slotName: String) {
    removeAllViews()

    val borderWidth = PixelUi.dimension(context, R.dimen.slot_border_width)
    val slotBackground = PixelUi.shape(
        background = PixelUi.color(context, R.color.slot_bg),
        border = when (slotName) {
            "tableau_empty" -> PixelUi.color(context, R.color.gold_dim)
            else -> PixelUi.color(context, R.color.gold)
        },
        borderWidth = if (slotName == "tableau_empty") {
            PixelUi.dp(context, 1)
        } else {
            borderWidth
        }
    )

    background = when (slotName) {
        "foundation_spades" -> PixelUi.drawable(context, R.drawable.foundation_spades)
        "foundation_hearts" -> PixelUi.drawable(context, R.drawable.foundation_hearts)
        "foundation_diamonds" -> PixelUi.drawable(context, R.drawable.foundation_diamonds)
        "foundation_clubs" -> PixelUi.drawable(context, R.drawable.foundation_clubs)
        else -> slotBackground
    } ?: slotBackground
}

// вставка карты в контейнер
fun FrameLayout.renderCardFrame(
    card: Card,
    stateName: String,
    fallbackWidth: Int,
    fallbackHeight: Int
) {
    removeAllViews()

    val width = width.takeIf { it > 0 } ?: fallbackWidth
    val height = height.takeIf { it > 0 } ?: fallbackHeight
    val sizeScale = width.toFloat() / PixelUi.cardWidth(context).toFloat()

    addView(
        createCardView(
            context = context,
            card = card,
            stateName = stateName,
            widthPx = width,
            heightPx = height,
            sizeScale = sizeScale
        ),
        PixelUi.matchParent()
    )
}

// вставка веера последних карт сброса
fun FrameLayout.renderWasteCards(
    cards: List<Card>,
    visibleCount: Int,
    stateName: String,
    cardWidthPx: Int,
    cardHeightPx: Int,
    fanOffsetPx: Int
) {
    removeAllViews()

    val visibleCards = cards.takeLast(visibleCount.coerceAtLeast(1))
    val sizeScale = cardWidthPx.toFloat() / PixelUi.cardWidth(context).toFloat()

    visibleCards.forEachIndexed { index, card ->
        // Золотая обводка только у верхней карты сброса.
        val cardState = if (index == visibleCards.lastIndex) stateName else "normal"

        addView(
            createCardView(
                context = context,
                card = card,
                stateName = cardState,
                widthPx = cardWidthPx,
                heightPx = cardHeightPx,
                sizeScale = sizeScale
            ),
            FrameLayout.LayoutParams(cardWidthPx, cardHeightPx).apply {
                leftMargin = index * fanOffsetPx
            }
        )
    }
}

// создание View карты
fun createCardView(
    context: Context,
    card: Card,
    stateName: String,
    widthPx: Int,
    heightPx: Int,
    sizeScale: Float = 1f
): View {
    val root = FrameLayout(context).apply {
        isClickable = false
        clipChildren = false
    }

    if (!card.isFaceUp || stateName.equals("facedown", true)) {
        root.background = PixelUi.drawable(context, R.drawable.card_back_pixel)
            ?: ColorDrawable(Color.TRANSPARENT)
        return root
    }

    // SVG-арт карты без программной подложки.
    root.background = ColorDrawable(Color.TRANSPARENT)

    val art = cardDrawable(context, card)
    if (art != null) {
        root.addView(
            ImageView(context).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                setImageDrawable(art)
            },
            PixelUi.matchParent()
        )
    } else {
        root.addView(
            TextView(context).apply {
                text = card.rankName + suitCode(card.suit)
                gravity = Gravity.CENTER
                setTextColor(PixelUi.color(context, R.color.ink))
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, heightPx * 0.34f * sizeScale)
                typeface = ResourcesCompat.getFont(context, R.font.medeo_pixel_square)
            },
            PixelUi.matchParent().apply { gravity = Gravity.CENTER }
        )
    }

    // Золотая обводка только у выбранной карты.
    if (stateName.equals("selected", true)) {
        root.addView(
            View(context).apply {
                background = PixelUi.shape(
                    background = Color.TRANSPARENT,
                    border = PixelUi.color(context, R.color.gold),
                    borderWidth = PixelUi.dimension(context, R.dimen.slot_border_width)
                )
            },
            PixelUi.matchParent()
        )
    }

    return root
}

// поиск drawable карты по достоинству и масти
private fun cardDrawable(context: Context, card: Card): Drawable? {
    val id = card.rankName + suitCode(card.suit)
    val resourceName = "card_${id.lowercase(Locale.ROOT)}"
    val resourceId = context.resources.getIdentifier(
        resourceName,
        "drawable",
        context.packageName
    )
    return if (resourceId != 0) PixelUi.drawable(context, resourceId) else null
}

// буквенный код масти
private fun suitCode(suit: Suit): String = when (suit) {
    Suit.SPADES -> "S"
    Suit.HEARTS -> "H"
    Suit.DIAMONDS -> "D"
    Suit.CLUBS -> "C"
}
