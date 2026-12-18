package com.pokerassistant.engine

fun main() {
    val calc = EquityCalculator(42)
    fun run(title: String, hero: String, board: String, vararg ranges: String) {
        val r = calc.calculate(Cards.parseAll(hero), Cards.parseAll(board), ranges.map { HandRange.parse(it) }, 200_000)
        println("$title\n  ${r.summary()}")
    }

    println("=== Kiểm tra thuật toán với đáp án đã biết ===")
    run("AA vs KK (đáp án ~81.9%)", "AsAh", "", "KK")
    run("AKs vs random (đáp án ~66.2%)", "AsKs", "", "random")
    run("AKs vs QQ (đáp án ~46%)", "AsKs", "", "QQ")
    run("Flush draw vs 2 đối thủ, range chặt", "Ah2h", "7h9hKc", "77+, ATs+, KQs, AJo+", "77+, ATs+, KQs, AJo+")

    val imp = ImprovementCalculator.compute(Cards.parseAll("Ah2h"), Cards.parseAll("7h9hKc"))!!
    println("Cải thiện: ${imp.currentName} -> Turn %.1f%%, hết River %.1f%%".format(imp.nextCard * 100, imp.byRiver * 100))

    println("\n=== Mô phỏng ván có nhiễu nhận diện ===")
    val sim = ScenarioSimulator(seed = 7)
    val pipeline = AnalysisPipeline(calc, AnalysisSettings(iterations = 20_000))
    repeat(2) { g ->
        println("Ván ${g + 1}:")
        for (s in sim.playthrough(opponents = 3, occlusionRate = 0.3, misreadRate = 0.2)) {
            val out = pipeline.analyze(s)
            val cards = "${Cards.format(s.hero)} | ${Cards.format(s.board)}"
            println("  [$cards] conf=${s.confidence} -> ${out.analysis?.equity?.summary() ?: "BỎ QUA: ${out.skipReason}"}")
        }
    }
}
