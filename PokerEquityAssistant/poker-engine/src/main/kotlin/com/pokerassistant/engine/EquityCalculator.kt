package com.pokerassistant.engine

import kotlin.math.sqrt

/** Kết quả là phân số 0..1. equity = win + phần chia của hòa. */
data class EquityResult(
    val win: Double,
    val tie: Double,
    val loss: Double,
    val equity: Double,
    val iterations: Int,
    val marginOfError: Double, // sai số 95% của equity
    val handName: String,
) {
    fun summary() = "Thắng %.1f%%  Hòa %.1f%%  Thua %.1f%%  (equity %.1f%% ±%.1f, %s)".format(
        win * 100, tie * 100, loss * 100, equity * 100, marginOfError * 100, handName
    )
}

/** Xorshift64 – nhanh, không khoá, mỗi luồng một bản. */
class FastRandom(seed: Long) {
    private var s = if (seed == 0L) 88172645463325252L else seed
    fun nextInt(bound: Int): Int {
        s = s xor (s shl 13); s = s xor (s ushr 7); s = s xor (s shl 17)
        return (s ushr 33).toInt() % bound
    }
}

class EquityCalculator(private val seed: Long = System.nanoTime()) {

    /**
     * @param hero      đúng 2 lá
     * @param board     0, 3, 4 hoặc 5 lá
     * @param opponents mỗi phần tử là range của 1 đối thủ (1..9 người)
     */
    fun calculate(
        hero: IntArray,
        board: IntArray,
        opponents: List<HandRange>,
        iterations: Int = 20_000,
        threads: Int = Runtime.getRuntime().availableProcessors().coerceIn(1, 4),
        cancel: () -> Boolean = { false },
    ): EquityResult {
        require(hero.size == 2) { "Cần đúng 2 lá bài tay" }
        require(board.size in intArrayOf(0, 3, 4, 5)) { "Bài chung phải có 0, 3, 4 hoặc 5 lá" }
        require(opponents.size in 1..9) { "Số đối thủ phải từ 1 đến 9" }
        val known = hero + board
        require(known.toSet().size == known.size) { "Có lá bài bị trùng" }

        var dead = 0L
        for (c in known) dead = dead or (1L shl c)
        val pools = opponents.map { it.available(dead) }
        require(pools.all { it.isNotEmpty() }) { "Range của đối thủ không còn tổ hợp nào khả dụng" }

        val nThreads = if (iterations < 2000) 1 else threads
        val per = iterations / nThreads
        val results = Array(nThreads) { DoubleArray(5) }
        val workers = (0 until nThreads).map { i ->
            Thread { results[i] = simulate(hero, board, pools, dead, per, FastRandom(seed + 7919L * (i + 1)), cancel) }
                .also { it.start() }
        }
        workers.forEach { it.join() }

        val w = DoubleArray(5)
        for (r in results) for (i in 0..4) w[i] += r[i]
        val valid = w[4]
        if (valid == 0.0) return EquityResult(0.0, 0.0, 0.0, 0.0, 0, 1.0, HandEvaluator.name(known))
        val equity = w[3] / valid
        val moe = 1.96 * sqrt(equity * (1 - equity) / valid)
        return EquityResult(w[0] / valid, w[1] / valid, w[2] / valid, equity, valid.toInt(), moe, HandEvaluator.name(known))
    }

    /** Trả về [win, tie, loss, equitySum, validIterations] */
    private fun simulate(
        hero: IntArray, board: IntArray, pools: List<IntArray>, dead: Long,
        n: Int, rng: FastRandom, cancel: () -> Boolean,
    ): DoubleArray {
        val buf = IntArray(7)
        for (i in board.indices) buf[2 + i] = board[i]
        val picked = IntArray(pools.size * 2)
        var win = 0.0; var tie = 0.0; var loss = 0.0; var eq = 0.0; var valid = 0.0

        for (iter in 0 until n) {
            if ((iter and 255) == 0 && cancel()) break
            var used = dead
            var ok = true
            for (o in pools.indices) {
                val pool = pools[o]
                var found = false
                var tries = 0
                while (tries < 40) {
                    val k = pool[rng.nextInt(pool.size)]
                    val a = k / 52; val b = k % 52
                    if ((((used shr a) or (used shr b)) and 1L) == 0L) {
                        used = used or (1L shl a) or (1L shl b)
                        picked[2 * o] = a; picked[2 * o + 1] = b
                        found = true; break
                    }
                    tries++
                }
                if (!found) { ok = false; break }
            }
            if (!ok) continue

            for (i in board.size until 5) {
                var c: Int
                do { c = rng.nextInt(52) } while (((used shr c) and 1L) != 0L)
                used = used or (1L shl c)
                buf[2 + i] = c
            }
            buf[0] = hero[0]; buf[1] = hero[1]
            val hs = HandEvaluator.evaluate(buf, 7)
            var best = -1; var tied = 0
            for (o in pools.indices) {
                buf[0] = picked[2 * o]; buf[1] = picked[2 * o + 1]
                val s = HandEvaluator.evaluate(buf, 7)
                if (s > best) { best = s; tied = 1 } else if (s == best) tied++
            }
            when {
                hs > best -> { win++; eq += 1.0 }
                hs == best -> { tie++; eq += 1.0 / (tied + 1) }
                else -> loss++
            }
            valid++
        }
        return doubleArrayOf(win, tie, loss, eq, valid)
    }
}
