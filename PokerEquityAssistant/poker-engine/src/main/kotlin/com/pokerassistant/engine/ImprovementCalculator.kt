package com.pokerassistant.engine

/**
 * Xác suất cải thiện NHÓM bài (VD: High card -> Pair, Pair -> Flush...), tính CHÍNH XÁC bằng liệt kê.
 * Lưu ý: nếu lá mới làm bàn chung có đôi, nhóm bài của bạn cũng tăng và được tính là "cải thiện".
 *
 * @property nextCard Flop: xác suất cải thiện ở Turn. Turn: xác suất cải thiện ở River.
 * @property byRiver  Xác suất cải thiện tính đến hết River (Flop: 2 lá nữa; Turn: bằng nextCard).
 */
data class ImprovementOdds(val currentCategory: Int, val nextCard: Double, val byRiver: Double) {
    val currentName get() = HandEvaluator.CATEGORY_NAMES[currentCategory]
}

object ImprovementCalculator {
    /** Chỉ có nghĩa khi board có 3 hoặc 4 lá; trả null nếu không. */
    fun compute(hero: IntArray, board: IntArray): ImprovementOdds? {
        if (board.size != 3 && board.size != 4) return null
        var dead = 0L
        val cards = IntArray(7)
        hero.forEachIndexed { i, c -> cards[i] = c; dead = dead or (1L shl c) }
        board.forEachIndexed { i, c -> cards[2 + i] = c; dead = dead or (1L shl c) }
        val n = 2 + board.size
        val cur = HandEvaluator.category(HandEvaluator.evaluate(cards, n))
        val rem = (0 until 52).filter { ((dead shr it) and 1L) == 0L }.toIntArray()

        var imp1 = 0
        for (c in rem) {
            cards[n] = c
            if (HandEvaluator.category(HandEvaluator.evaluate(cards, n + 1)) > cur) imp1++
        }
        val next = imp1.toDouble() / rem.size
        if (board.size == 4) return ImprovementOdds(cur, next, next)

        var imp2 = 0; var total = 0
        for (i in rem.indices) for (j in i + 1 until rem.size) {
            cards[5] = rem[i]; cards[6] = rem[j]
            if (HandEvaluator.category(HandEvaluator.evaluate(cards, 7)) > cur) imp2++
            total++
        }
        return ImprovementOdds(cur, next, imp2.toDouble() / total)
    }
}
