package com.pokerassistant.engine

/**
 * Đánh giá 2..7 lá bài. Trả về điểm Int: điểm càng cao bài càng mạnh.
 * Điểm = (nhóm bài shl 20) | 5 nibble kicker.  Không cấp phát bộ nhớ -> nhanh cho Monte Carlo.
 */
object HandEvaluator {
    val CATEGORY_NAMES = arrayOf(
        "High card", "Pair", "Two pair", "Three of a kind", "Straight",
        "Flush", "Full house", "Four of a kind", "Straight flush"
    )

    fun category(score: Int) = score ushr 20
    fun name(cards: IntArray) = CATEGORY_NAMES[category(evaluate(cards, cards.size))]

    fun evaluate(c: IntArray, n: Int = c.size): Int {
        val rc = IntArray(13)
        val sm = IntArray(4)
        val sc = IntArray(4)
        var mask = 0
        for (i in 0 until n) {
            val r = c[i] shr 2
            val s = c[i] and 3
            rc[r]++; sc[s]++
            sm[s] = sm[s] or (1 shl r)
            mask = mask or (1 shl r)
        }

        // Thùng / Thùng phá sảnh (với tối đa 7 lá, thùng không thể cùng tứ quý/cù lũ)
        for (s in 0..3) if (sc[s] >= 5) {
            val sh = straightHigh(sm[s])
            return if (sh >= 0) pack(8, sh + 1, 1) else pack(5, fill(sm[s], 5, 0), 5)
        }

        var quad = -1; var t1 = -1; var t2 = -1; var p1 = -1; var p2 = -1
        for (r in 12 downTo 0) when (rc[r]) {
            4 -> quad = r
            3 -> if (t1 < 0) t1 = r else t2 = r
            2 -> if (p1 < 0) p1 = r else if (p2 < 0) p2 = r
        }

        if (quad >= 0) {
            val rest = mask and (1 shl quad).inv()
            return pack(7, fill(rest, 1, quad + 1), 2)
        }
        if (t1 >= 0 && (t2 >= 0 || p1 >= 0)) {
            val pr = maxOf(t2, p1)
            return pack(6, ((t1 + 1) shl 4) or (pr + 1), 2)
        }
        val sh = straightHigh(mask)
        if (sh >= 0) return pack(4, sh + 1, 1)
        if (t1 >= 0) {
            val rest = mask and (1 shl t1).inv()
            return pack(3, fill(rest, 2, t1 + 1), 3)
        }
        if (p2 >= 0) {
            val rest = mask and ((1 shl p1) or (1 shl p2)).inv()
            return pack(2, fill(rest, 1, ((p1 + 1) shl 4) or (p2 + 1)), 3)
        }
        if (p1 >= 0) {
            val rest = mask and (1 shl p1).inv()
            return pack(1, fill(rest, 3, p1 + 1), 4)
        }
        return pack(0, fill(mask, 5, 0), 5)
    }

    private fun pack(cat: Int, acc: Int, nibbles: Int) = (cat shl 20) or (acc shl (4 * (5 - nibbles)))

    /** Thêm k rank cao nhất của mask vào acc (mỗi rank = 1 nibble, lưu rank+1). */
    private fun fill(mask: Int, k: Int, acc: Int): Int {
        var a = acc
        var left = k
        var r = 12
        while (r >= 0 && left > 0) {
            if ((mask and (1 shl r)) != 0) { a = (a shl 4) or (r + 1); left-- }
            r--
        }
        while (left > 0) { a = a shl 4; left-- }
        return a
    }

    /** Rank cao nhất của sảnh, -1 nếu không có. A-2-3-4-5 trả về 3. */
    private fun straightHigh(mask: Int): Int {
        for (h in 12 downTo 4) {
            val m = 0x1F shl (h - 4)
            if ((mask and m) == m) return h
        }
        return if ((mask and 0x100F) == 0x100F) 3 else -1
    }
}
