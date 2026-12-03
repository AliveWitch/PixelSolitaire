package com.example.pixelsolitaire.game

data class Card(
    val suit: Suit,
    val rank: Int,
    val isFaceUp: Boolean = false
) {

    init {
        require(rank in 1..13) { "Достоинство карты должно быть от 1 до 13" }
    }

    // Получение названия достоинства
    val rankName: String
        get() = when (rank) {
            1 -> "A"
            11 -> "J"
            12 -> "Q"
            13 -> "K"
            else -> rank.toString()
        }

    // Проверка цвета карты
    val isRed: Boolean get() = suit.isRed

    // Переворот карты
    fun flip(): Card { return copy(isFaceUp = !isFaceUp) }
}
