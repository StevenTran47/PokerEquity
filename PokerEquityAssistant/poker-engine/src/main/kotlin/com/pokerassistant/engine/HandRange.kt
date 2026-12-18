package com.pokerassistant.engine

/**
 * Khoảng bài (range) của đối thủ. Cú pháp:
 *   "random" hoặc "*"          mọi bài
 *   "AA", "TT+", "22-55"       đôi
 *   "AKs", "AKo", "AK"         suited / offsuit / cả hai
 *   "ATs+", "A2s-A5s"          dải kicker
 *   "AhKd"                     đúng 1 tổ hợp
 * Nhiều phần tử cách nhau bằng dấu phẩy. VD: "77+, ATs+, KQs, AJo+"
 */
class HandRange private constructor(private val combos: IntArray, val description: String) {

    val size get() = combos.size

    /** Các tổ hợp (key = a*52+b, a<b) không trùng với lá đã biết (bitmask [dead]). */
    fun available(dead: Long): IntArray {
        val out = IntArray(combos.size)
        var n = 0
        for (k in combos) {
            val a = k / 52
            val b = k % 52
            if ((((dead shr a) or (dead shr b)) and 1L) == 0L) out[n++] = k
        }
        return out.copyOf(n)
    }

    companion object {
        val RANDOM: HandRange by lazy { parse("random") }

        val PRESETS = mapOf(
            "Ngẫu nhiên" to "random",
            "Rất chặt (top ~6%)" to "TT+, AQs+, AKo",
            "Chặt (top ~15%)" to "77+, ATs+, KQs, AJo+, KQo",
            "Trung bình (top ~30%)" to "44+, A2s+, K9s+, Q9s+, J9s+, T9s, 98s, ATo+, KTo+, QJo",
        )

        private fun key(a: Int, b: Int) = if (a < b) a * 52 + b else b * 52 + a
        private fun rank(ch: Char): Int {
            val r = Cards.RANKS.indexOf(ch.uppercaseChar())
            require(r >= 0) { "Rank không hợp lệ: '$ch'" }
            return r
        }

        private class Shape(val hi: Int, val lo: Int, val mode: Char) // mode: p=đôi s o b

        private fun shape(s: String): Shape {
            require(s.length in 2..3) { "Cú pháp range sai: '$s'" }
            val a = rank(s[0]); val b = rank(s[1])
            if (a == b) { require(s.length == 2) { "Đôi không có s/o: '$s'" }; return Shape(a, a, 'p') }
            val mode = if (s.length == 3) s[2].lowercaseChar() else 'b'
            require(mode == 's' || mode == 'o' || mode == 'b') { "Cú pháp range sai: '$s'" }
            return Shape(maxOf(a, b), minOf(a, b), mode)
        }

        private fun addPair(r: Int, out: MutableSet<Int>) {
            for (s1 in 0..3) for (s2 in s1 + 1..3) out.add(key(Cards.make(r, s1), Cards.make(r, s2)))
        }

        private fun addNonPair(hi: Int, lo: Int, mode: Char, out: MutableSet<Int>) {
            for (s1 in 0..3) for (s2 in 0..3) {
                if (mode == 's' && s1 != s2) continue
                if (mode == 'o' && s1 == s2) continue
                out.add(key(Cards.make(hi, s1), Cards.make(lo, s2)))
            }
        }

        private fun expand(tok: String, out: MutableSet<Int>) {
            if (tok.length == 4 && tok[1].lowercaseChar() in Cards.SUITS && tok[3].lowercaseChar() in Cards.SUITS) {
                val a = Cards.parse(tok.substring(0, 2)); val b = Cards.parse(tok.substring(2, 4))
                require(a != b) { "Hai lá giống nhau: '$tok'" }
                out.add(key(a, b)); return
            }
            if (tok.contains('-')) {
                val parts = tok.split('-')
                require(parts.size == 2) { "Cú pháp range sai: '$tok'" }
                val s1 = shape(parts[0]); val s2 = shape(parts[1])
                if (s1.mode == 'p' && s2.mode == 'p') {
                    for (r in minOf(s1.hi, s2.hi)..maxOf(s1.hi, s2.hi)) addPair(r, out)
                } else {
                    require(s1.mode != 'p' && s2.mode != 'p' && s1.hi == s2.hi && s1.mode == s2.mode) { "Dải không hợp lệ: '$tok'" }
                    for (lo in minOf(s1.lo, s2.lo)..maxOf(s1.lo, s2.lo)) addNonPair(s1.hi, lo, s1.mode, out)
                }
                return
            }
            if (tok.endsWith('+')) {
                val sh = shape(tok.dropLast(1))
                if (sh.mode == 'p') for (r in sh.hi..12) addPair(r, out)
                else for (lo in sh.lo until sh.hi) addNonPair(sh.hi, lo, sh.mode, out)
                return
            }
            val sh = shape(tok)
            if (sh.mode == 'p') addPair(sh.hi, out) else addNonPair(sh.hi, sh.lo, sh.mode, out)
        }

        fun parse(text: String): HandRange {
            val tokens = text.split(Regex("[,;\\s]+")).filter { it.isNotBlank() }
            require(tokens.isNotEmpty()) { "Range rỗng" }
            val set = LinkedHashSet<Int>()
            for (t in tokens) {
                if (t.equals("random", true) || t == "*") {
                    for (a in 0 until 52) for (b in a + 1 until 52) set.add(a * 52 + b)
                } else expand(t, set)
            }
            return HandRange(set.toIntArray(), text.trim())
        }
    }
}
