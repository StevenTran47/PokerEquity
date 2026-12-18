package com.pokerassistant.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class HandEvaluatorTest {
    private fun score(s: String) = HandEvaluator.evaluate(Cards.parseAll(s))

    @Test fun categoriesAreOrdered() {
        val hands = listOf(
            "Ah Kd 9c 7s 4d 3h 2c", "Ah Ad 9c 7s 4d 3h 2c", "Ah Ad 9c 9s 4d 3h 2c",
            "Ah Ad Ac 9s 4d 3h 7c", "5h 6d 7c 8s 9d Kh 2c", "2h 5h 9h Jh Kh 3c 4d",
            "Ah Ad Ac Ks Kd 3h 7c", "Ah Ad Ac As Kd 3h 7c", "5h 6h 7h 8h 9h Kd 2c",
        ).map(::score)
        hands.forEachIndexed { i, s -> assertEquals(i, HandEvaluator.category(s)) }
        assertEquals(hands, hands.sorted())
    }

    @Test fun wheelLosesToSixHighStraight() {
        assertTrue(score("Ah 2d 3c 4s 5d Kh 9c") < score("6h 2d 3c 4s 5d Kh 9c"))
        assertEquals(4, HandEvaluator.category(score("Ah 2d 3c 4s 5d Kh 9c")))
    }

    @Test fun kickersDecide() {
        assertTrue(score("Ah Ad Kc 7s 4d 3h 2c") > score("Ah Ad Qc 7s 4d 3h 2c"))
    }
}

class HandRangeTest {
    private fun count(s: String) = HandRange.parse(s).size
    @Test fun counts() {
        assertEquals(6, count("AA")); assertEquals(4, count("AKs")); assertEquals(12, count("AKo"))
        assertEquals(16, count("AK")); assertEquals(18, count("QQ+")); assertEquals(24, count("22-55"))
        assertEquals(16, count("ATs+")); assertEquals(16, count("A2s-A5s")); assertEquals(1, count("AhKd"))
        assertEquals(1326, count("random"))
    }
    @Test fun deadCardsRemoved() {
        assertEquals(3, HandRange.parse("AA").available(1L shl Cards.parse("As")).size)
    }
}

class EquityTest {
    private val calc = EquityCalculator(1)

    @Test fun acesVsKings() {
        val r = calc.calculate(Cards.parseAll("AsAh"), IntArray(0), listOf(HandRange.parse("KK")), 200_000)
        assertTrue(r.equity in 0.80..0.84, "equity=${r.equity}")
    }
    @Test fun akSuitedVsRandom() {
        val r = calc.calculate(Cards.parseAll("AsKs"), IntArray(0), listOf(HandRange.RANDOM), 200_000)
        assertTrue(r.equity in 0.64..0.69, "equity=${r.equity}")
    }
    @Test fun royalFlushAlwaysWins() {
        val r = calc.calculate(Cards.parseAll("AsKs"), Cards.parseAll("QsJsTs2c3d"), listOf(HandRange.RANDOM), 5000)
        assertEquals(1.0, r.win, 1e-9)
    }
    @Test fun probabilitiesSumToOne() {
        val r = calc.calculate(Cards.parseAll("7c7d"), Cards.parseAll("2h9sKd"), List(3) { HandRange.RANDOM }, 20_000)
        assertEquals(1.0, r.win + r.tie + r.loss, 1e-9)
    }
    @Test fun flushDrawOuts() {
        val o = assertNotNull(ImprovementCalculator.compute(Cards.parseAll("Ah2h"), Cards.parseAll("7h9hKc")))
        assertEquals(23.0 / 47, o.nextCard, 1e-9)
    }
    @Test fun pipelineRejectsDuplicates() {
        val p = AnalysisPipeline()
        val out = p.analyze(GameState(listOf(0, 1), listOf(1, 5, 9), 2, 0.95f))
        assertNotNull(out.skipReason)
    }
}
