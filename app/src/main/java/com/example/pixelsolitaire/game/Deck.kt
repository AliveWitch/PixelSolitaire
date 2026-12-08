package com.example.pixelsolitaire.game

class Deck private constructor(
    private val cards: MutableList<Card>
) {

    // Количество оставшихся карт
    val remainingCount: Int get() = cards.size

    // Получение следующей карты
    fun draw(): Card? {
        if (cards.isEmpty()) {
            return null
        }

        return cards.removeAt(cards.lastIndex)
    }
    // Проверка, пуста ли колода
    fun isEmpty(): Boolean { return cards.isEmpty() }

    companion object {
        // Создание и перемешивание новой колоды
        fun shuffled(seed: Long? = null): Deck {

            val cards = mutableListOf<Card>()

            for (suit in Suit.values()) {
                for (rank in 1..13) {
                    cards.add(
                        Card(
                            suit = suit,
                            rank = rank
                        )
                    )
                }
            }
            if (seed == null) {
                cards.shuffle()
            } else {
                cards.shuffle(java.util.Random(seed))
            }
            return Deck(cards)
        }
    }
}
