package com.pokerassistant.engine

/**
 * Lá bài mã hoá thành Int 0..51: id = rank * 4 + suit.
 * rank: 0=2 ... 12=A.  suit: 0=c(chuồn) 1=d(rô) 2=h(cơ) 3=s(bích).
 */
object Cards {
    const val RANKS = "23456789TJQKA"
    const val SUITS = "cdhs"

    fun make(rank: Int, suit: Int) = rank * 4 + suit
    fun rank(card: Int) = card shr 2
    fun suit(card: Int) = card and 3

    fun parse(s: String): Int {
        require(s.length == 2) { "Lá bài không hợp lệ: '$s'" }
        val r = RANKS.indexOf(s[0].uppercaseChar())
        val su = SUITS.indexOf(s[1].lowercaseChar())
        require(r >= 0 && su >= 0) { "Lá bài không hợp lệ: '$s'" }
        return make(r, su)
    }

    /** "AhKd" hoặc "Ah Kd" hoặc "Ah,Kd" -> [Ah, Kd] */
    fun parseAll(s: String): IntArray =
        s.filter { !it.isWhitespace() && it != ',' }.chunked(2).map(::parse).toIntArray()

    fun str(card: Int) = "${RANKS[rank(card)]}${SUITS[suit(card)]}"
    fun format(cards: IntArray) = cards.joinToString(" ") { str(it) }
    fun format(cards: List<Int>) = cards.joinToString(" ") { str(it) }
}
