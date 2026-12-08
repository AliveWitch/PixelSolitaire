
package com.example.pixelsolitaire.game

data class GameState(

    // Карты, которые ещё не открыты из колоды
    val stock: List<Card>,

    // Открытые карты из колоды
    val waste: List<Card>,

    // Семь игровых столбцов
    val tableau: List<List<Card>>,

    // Четыре базовые стопки по мастям
    val foundations: Map<Suit, List<Card>>,

    // Количество совершённых ходов
    val moves: Int = 0,

    // Сколько карт открывается из колоды за один раз (1 или 3).
    val drawCount: Int = 1
) {

    // Количество карт на всём поле
    val totalCards: Int
        get() = stock.size +
                waste.size +
                tableau.sumOf { it.size } +
                foundations.values.sumOf { it.size }
    // Проверка завершения игры
    val isWon: Boolean
        get() = foundations.values.all { it.size == 13 }
}
