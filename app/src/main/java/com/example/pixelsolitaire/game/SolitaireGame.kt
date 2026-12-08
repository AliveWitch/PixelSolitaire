
package com.example.pixelsolitaire.game

class SolitaireGame {

    // Создание новой партии
    fun createNewGame(drawCount: Int = 1, seed: Long? = null): GameState {

        val deck = Deck.shuffled(seed)

        // Создаём семь игровых столбцов
        val tableau = mutableListOf<List<Card>>()

        for (columnIndex in 0 until 7) {

            val column = mutableListOf<Card>()

            // Количество карт равно номеру столбца + 1
            repeat(columnIndex + 1) {

                val card = deck.draw()

                if (card != null) {
                    column.add(card)
                }
            }

            // Открываем последнюю карту столбца
            val lastIndex = column.lastIndex

            column[lastIndex] = column[lastIndex].copy(
                isFaceUp = true
            )

            tableau.add(column)
        }

        // Забираем оставшиеся 24 карты
        val stock = mutableListOf<Card>()

        while (!deck.isEmpty()) {
            val card = deck.draw()

            if (card != null) {
                stock.add(card)
            }
        }

        // Создаём пустые базовые стопки
        val foundations = Suit.values().associateWith {
            emptyList<Card>()
        }

        return GameState(
            stock = stock,
            waste = emptyList(),
            tableau = tableau,
            foundations = foundations,
            moves = 0,
            drawCount = drawCount.coerceIn(1, 3)
        )
    }

    fun drawFromStock(state: GameState): GameState {
        // Если колода не пуста — открываем одну или три карты
        if (state.stock.isNotEmpty()) {
            val drawCount = state.drawCount.coerceIn(1, 3)
            val cardsToDraw = state.stock.takeLast(drawCount)
            val remainingStock = state.stock.dropLast(cardsToDraw.size)

            return state.copy(
                stock = remainingStock,
                waste = state.waste + cardsToDraw.map { it.copy(isFaceUp = true) },
                moves = state.moves + 1
            )
        }

        // Если колода пуста, возвращаем сброшенные карты
        if (state.waste.isNotEmpty()) {
            return state.copy(
                stock = state.waste
                    .asReversed()
                    .map { it.copy(isFaceUp = false) },
                waste = emptyList(),
                moves = state.moves + 1
            )
        }

        // Если обе стопки пусты, ничего не меняем
        return state
    }

    fun moveTableauCards(
        state: GameState,
        fromColumn: Int,
        cardIndex: Int,
        toColumn: Int
    ): GameState {

        // Проверяем правильность номеров столбцов
        if (fromColumn !in state.tableau.indices ||
            toColumn !in state.tableau.indices
        ) {
            return state
        }

        // Нельзя перемещать карты в тот же столбец
        if (fromColumn == toColumn) return state

        val source = state.tableau[fromColumn]
        val destination = state.tableau[toColumn]

        // Проверяем, существует ли выбранная карта
        if (cardIndex !in source.indices) return state

        val movingCards = source.drop(cardIndex)
        val firstCard = movingCards.first()

        // Нельзя перемещать закрытые карты
        if (!firstCard.isFaceUp) return state

        // Проверяем, можно ли положить карты на целевой столбец
        if (destination.isEmpty()) {
            // На пустой столбец разрешён только король
            if (firstCard.rank != 13) return state
        } else {
            val destinationCard = destination.last()

            val correctRank =
                destinationCard.rank == firstCard.rank + 1

            val differentColors =
                destinationCard.isRed != firstCard.isRed

            if (!correctRank || !differentColors) {
                return state
            }
        }

        // Создаём копии столбцов
        val newTableau = state.tableau.map { it.toMutableList() }

        // Убираем выбранные карты из исходного столбца
        newTableau[fromColumn].subList(
            cardIndex,
            newTableau[fromColumn].size
        ).clear()

        // Добавляем карты в целевой столбец
        newTableau[toColumn].addAll(movingCards)

        // Если в исходном столбце осталась закрытая карта,
        // переворачиваем её
        val remainingCards = newTableau[fromColumn]

        if (remainingCards.isNotEmpty()) {
            val lastIndex = remainingCards.lastIndex

            if (!remainingCards[lastIndex].isFaceUp) {
                remainingCards[lastIndex] =
                    remainingCards[lastIndex].copy(isFaceUp = true)
            }
        }

        return state.copy(
            tableau = newTableau.map { it.toList() },
            moves = state.moves + 1
        )
    }

    fun moveWasteToTableau(
        state: GameState,
        toColumn: Int
    ): GameState {

        // Проверяем номер целевого столбца
        if (toColumn !in state.tableau.indices) {
            return state
        }

        // Если сброс пуст, перемещать нечего
        if (state.waste.isEmpty()) {
            return state
        }

        // Берём верхнюю карту сброса
        val card = state.waste.last()

        val destination = state.tableau[toColumn]

        // Проверяем правила перемещения
        if (destination.isEmpty()) {
            // На пустой столбец можно положить только короля
            if (card.rank != 13) return state
        } else {
            val destinationCard = destination.last()

            val correctRank =
                destinationCard.rank == card.rank + 1

            val differentColors =
                destinationCard.isRed != card.isRed

            if (!correctRank || !differentColors) {
                return state
            }
        }

        // Создаём копию игрового поля
        val newTableau = state.tableau.map { it.toMutableList() }

        // Добавляем карту в выбранный столбец
        newTableau[toColumn].add(card.copy(isFaceUp = true))

        return state.copy(
            waste = state.waste.dropLast(1),
            tableau = newTableau.map { it.toList() },
            moves = state.moves + 1
        )
    }

    // Проверяем, можно ли положить карту в базовую стопку
    private fun canMoveToFoundation(
        card: Card,
        state: GameState
    ): Boolean {

        val foundation = state.foundations[card.suit] ?: return false

        // Если стопка пустая, разрешён только туз
        if (foundation.isEmpty()) {
            return card.rank == 1
        }

        // Следующая карта должна быть на единицу старше
        return card.rank == foundation.last().rank + 1
    }

    // Перемещение карты из сброса в базовую стопку
    fun moveWasteToFoundation(state: GameState): GameState {

        if (state.waste.isEmpty()) return state

        val card = state.waste.last()

        if (!canMoveToFoundation(card, state)) return state

        val newFoundations = state.foundations.toMutableMap()

        newFoundations[card.suit] =
            newFoundations[card.suit].orEmpty() + card

        return state.copy(
            waste = state.waste.dropLast(1),
            foundations = newFoundations,
            moves = state.moves + 1
        )
    }

    // Перемещение верхней карты столбца в базовую стопку
    fun moveTableauToFoundation(
        state: GameState,
        fromColumn: Int
    ): GameState {

        if (fromColumn !in state.tableau.indices) return state

        val column = state.tableau[fromColumn]

        if (column.isEmpty()) return state

        val card = column.last()

        if (!card.isFaceUp) return state

        if (!canMoveToFoundation(card, state)) return state

        val newTableau = state.tableau.map { it.toMutableList() }
        newTableau[fromColumn].removeAt(newTableau[fromColumn].lastIndex)

        // Открываем предыдущую карту, если она была закрыта
        val remainingCards = newTableau[fromColumn]

        if (remainingCards.isNotEmpty()) {
            val lastIndex = remainingCards.lastIndex

            if (!remainingCards[lastIndex].isFaceUp) {
                remainingCards[lastIndex] =
                    remainingCards[lastIndex].copy(isFaceUp = true)
            }
        }

        val newFoundations = state.foundations.toMutableMap()

        newFoundations[card.suit] =
            newFoundations[card.suit].orEmpty() + card

        return state.copy(
            tableau = newTableau.map { it.toList() },
            foundations = newFoundations,
            moves = state.moves + 1
        )
    }

}
