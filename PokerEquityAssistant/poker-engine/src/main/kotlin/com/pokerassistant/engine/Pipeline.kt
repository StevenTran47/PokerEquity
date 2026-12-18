package com.pokerassistant.engine

import kotlin.random.Random

/** Trạng thái bàn chơi do tầng nhận diện (hoặc bộ mô phỏng) cung cấp. */
data class GameState(
    val hero: List<Int>,
    val board: List<Int>,
    val opponents: Int,
    val confidence: Float, // 0..1 – độ tin cậy nhận diện
)

data class AnalysisSettings(
    val iterations: Int = 20_000,
    val opponentRange: HandRange = HandRange.RANDOM,
    val minConfidence: Float = 0.6f,
)

data class Analysis(val state: GameState, val equity: EquityResult, val improvement: ImprovementOdds?)

/** Hoặc có kết quả, hoặc có lý do bỏ qua (để UI hiển thị "đang chờ..."). */
data class AnalysisOutcome(val analysis: Analysis?, val skipReason: String?)

/**
 * Cầu nối giữa nhận diện và tính toán: kiểm tra dữ liệu, chống nhận diện sai,
 * và chỉ tính lại khi trạng thái thực sự thay đổi.
 */
class AnalysisPipeline(
    private val calculator: EquityCalculator = EquityCalculator(),
    var settings: AnalysisSettings = AnalysisSettings(),
) {
    private var lastKey: String? = null
    private var lastAnalysis: Analysis? = null

    fun analyze(state: GameState, cancel: () -> Boolean = { false }): AnalysisOutcome {
        if (state.confidence < settings.minConfidence) return skip("Độ tin cậy nhận diện thấp")
        if (state.hero.size != 2) return skip("Chưa thấy đủ 2 lá bài tay")
        if (state.board.size !in intArrayOf(0, 3, 4, 5)) return skip("Bài chung nhận diện chưa hợp lệ (${state.board.size} lá)")
        if (state.opponents !in 1..9) return skip("Số đối thủ không hợp lệ")
        val all = state.hero + state.board
        if (all.any { it !in 0..51 }) return skip("Lá bài ngoài phạm vi")
        if (all.toSet().size != all.size) return skip("Phát hiện lá bài trùng (nhận diện sai)")

        val key = "${state.hero.sorted()}|${state.board.sorted()}|${state.opponents}|" +
            "${settings.iterations}|${settings.opponentRange.description}"
        if (key == lastKey) return AnalysisOutcome(lastAnalysis, null)

        val h = state.hero.toIntArray()
        val b = state.board.toIntArray()
        val eq = calculator.calculate(h, b, List(state.opponents) { settings.opponentRange }, settings.iterations, cancel = cancel)
        val analysis = Analysis(state, eq, ImprovementCalculator.compute(h, b))
        lastKey = key; lastAnalysis = analysis
        return AnalysisOutcome(analysis, null)
    }

    private fun skip(reason: String) = AnalysisOutcome(null, reason)
}

/**
 * Mô phỏng một ván (preflop -> flop -> turn -> river) có nhiễu nhận diện,
 * để kiểm tra thuật toán & pipeline trước khi kết nối với màn hình thật.
 */
class ScenarioSimulator(seed: Long = 1L) {
    private val rnd = Random(seed)

    fun playthrough(opponents: Int = 2, occlusionRate: Double = 0.0, misreadRate: Double = 0.0): List<GameState> {
        val deck = (0 until 52).shuffled(rnd)
        val hero = deck.take(2)
        val board = deck.subList(2, 7)
        return listOf(0, 3, 4, 5).map { n ->
            var h = hero
            var b = board.take(n)
            var conf = 0.98f
            if (n > 0 && rnd.nextDouble() < occlusionRate) { b = b.dropLast(1); conf = 0.75f } // 1 lá bị che
            if (rnd.nextDouble() < misreadRate) {                                              // đọc nhầm 1 lá
                val all = (h + b).toMutableList()
                all[rnd.nextInt(all.size)] = rnd.nextInt(52)
                h = all.take(2); b = all.drop(2); conf = 0.8f
            }
            GameState(h, b, opponents, conf)
        }
    }
}
