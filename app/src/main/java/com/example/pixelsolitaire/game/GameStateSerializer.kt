package com.example.pixelsolitaire.game

object GameStateSerializer {
    private const val VERSION = "PS1"

    // Разделители подобраны так, чтобы не встречаться внутри данных карт.
    private const val FIELD_DELIMITER = "|"
    private const val GROUP_DELIMITER = "/"
    private const val LIST_DELIMITER = ";"
    private const val CARD_DELIMITER = ","
    private const val KEY_DELIMITER = ":"

    fun serialize(state: GameState): String {
        val stock = encodeList(state.stock)
        val waste = encodeList(state.waste)

        val tableau = (0 until 7).joinToString(GROUP_DELIMITER) { index ->
            encodeList(state.tableau.getOrElse(index) { emptyList() })
        }

        val foundations = Suit.values().joinToString(GROUP_DELIMITER) { suit ->
            "${suit.name}$KEY_DELIMITER${encodeList(state.foundations[suit].orEmpty())}"
        }

        return listOf(
            VERSION,
            "stock=$stock",
            "waste=$waste",
            "tableau=$tableau",
            "foundations=$foundations",
            "moves=${state.moves}",
            "drawCount=${state.drawCount}"
        ).joinToString(FIELD_DELIMITER)
    }

    fun deserialize(data: String): GameState {
        val parts = data.split(FIELD_DELIMITER)
        require(parts.size in 6..7 && parts[0] == VERSION) {
            "Неверный формат сохранения"
        }

        val stock = decodeList(parts[1].afterPrefix("stock="))
        val waste = decodeList(parts[2].afterPrefix("waste="))

        val tableauParts = parts[3]
            .afterPrefix("tableau=")
            .split(GROUP_DELIMITER, limit = 7)
        require(tableauParts.size == 7) {
            "Ожидалось 7 столбцов"
        }
        val tableau = tableauParts.map { decodeList(it) }

        val foundationParts = parts[4]
            .afterPrefix("foundations=")
            .split(GROUP_DELIMITER, limit = 4)
        require(foundationParts.size == 4) {
            "Ожидалось 4 базовые стопки"
        }

        val foundations = linkedMapOf<Suit, List<Card>>()
        for (entry in foundationParts) {
            val keyValue = entry.split(KEY_DELIMITER, limit = 2)
            require(keyValue.size == 2) {
                "Некорректная базовая стопка: $entry"
            }
            val suit = try {
                Suit.valueOf(keyValue[0])
            } catch (e: IllegalArgumentException) {
                throw IllegalArgumentException("Неизвестная масть: ${keyValue[0]}", e)
            }
            foundations[suit] = decodeList(keyValue[1])
        }
        require(foundations.keys.containsAll(Suit.values().toList())) {
            "Не заданы все масти"
        }

        val moves = parts[5]
            .afterPrefix("moves=")
            .toIntOrNull()
            ?: throw IllegalArgumentException("Неверное количество ходов")

        val drawCount = if (parts.size >= 7) {
            parts[6]
                .afterPrefix("drawCount=")
                .toIntOrNull()
                ?.coerceIn(1, 3)
                ?: 1
        } else {
            1
        }

        return GameState(
            stock = stock,
            waste = waste,
            tableau = tableau,
            foundations = foundations,
            moves = moves,
            drawCount = drawCount
        )
    }

    private fun encodeList(cards: List<Card>): String =
        cards.joinToString(LIST_DELIMITER) { encodeCard(it) }

    private fun decodeList(raw: String): List<Card> =
        if (raw.isEmpty()) {
            emptyList()
        } else {
            raw.split(LIST_DELIMITER).map { decodeCard(it) }
        }

    private fun encodeCard(card: Card): String =
        listOf(
            card.suit.name,
            card.rank.toString(),
            if (card.isFaceUp) "1" else "0"
        ).joinToString(CARD_DELIMITER)

    private fun decodeCard(raw: String): Card {
        val parts = raw.split(CARD_DELIMITER, limit = 3)
        require(parts.size == 3) { "Некорректная карта: $raw" }

        val suit = try {
            Suit.valueOf(parts[0])
        } catch (e: IllegalArgumentException) {
            throw IllegalArgumentException("Неизвестная масть: ${parts[0]}", e)
        }

        val rank = parts[1].toIntOrNull()
            ?: throw IllegalArgumentException("Неверное достоинство: ${parts[1]}")

        val isFaceUp = when (parts[2]) {
            "1" -> true
            "0" -> false
            else -> throw IllegalArgumentException(
                "Неверный признак переворота: ${parts[2]}"
            )
        }

        return Card(suit = suit, rank = rank, isFaceUp = isFaceUp)
    }

    private fun String.afterPrefix(prefix: String): String {
        require(startsWith(prefix)) { "Ожидался префикс $prefix" }
        return removePrefix(prefix)
    }
}
