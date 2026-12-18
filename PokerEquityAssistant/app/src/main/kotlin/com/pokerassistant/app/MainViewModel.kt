package com.pokerassistant.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pokerassistant.engine.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.launch

/** slots: 0-1 = bài tay, 2-4 = flop, 5 = turn, 6 = river */
data class UiState(
    val slots: List<Int?> = List(7) { null },
    val opponents: Int = 1,
    val rangeText: String = "random",
    val rangeError: String? = null,
    val iterations: Int = 20_000,
    val busy: Boolean = false,
    val analysis: Analysis? = null,
    val message: String? = "Chọn 2 lá bài tay bên dưới",
)

class MainViewModel : ViewModel() {
    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui.asStateFlow()
    private var job: Job? = null

    fun tapCard(card: Int) {
        val s = _ui.value.slots
        if (card in s) return
        val i = s.indexOfFirst { it == null }
        if (i < 0) return
        change { it.copy(slots = s.toMutableList().also { l -> l[i] = card }) }
    }

    fun clearSlot(i: Int) = change { it.copy(slots = it.slots.toMutableList().also { l -> l[i] = null }) }
    fun clearAll() = change { it.copy(slots = List(7) { null }) }

    /** Mô phỏng: chia ngẫu nhiên bài tay + flop để thử thuật toán. */
    fun deal() {
        val d = (0 until 52).shuffled()
        change { it.copy(slots = listOf(d[0], d[1], d[2], d[3], d[4], null, null)) }
    }

    fun setOpponents(n: Int) = change { it.copy(opponents = n.coerceIn(1, 9)) }
    fun setRange(text: String) = change { it.copy(rangeText = text) }
    fun setIterations(n: Int) = change { it.copy(iterations = n) }

    private fun change(f: (UiState) -> UiState) {
        _ui.update(f)
        recalc()
    }

    private fun recalc() {
        job?.cancel()
        val st = _ui.value
        val hero = st.slots.take(2).filterNotNull()
        val board = st.slots.drop(2).filterNotNull()

        val range = try {
            HandRange.parse(st.rangeText)
        } catch (e: IllegalArgumentException) {
            _ui.update { it.copy(rangeError = e.message, analysis = null, busy = false, message = null) }
            return
        }
        _ui.update { it.copy(rangeError = null) }

        if (hero.size < 2) {
            _ui.update { it.copy(analysis = null, busy = false, message = "Chọn 2 lá bài tay bên dưới") }
            return
        }
        _ui.update { it.copy(busy = true) }
        job = viewModelScope.launch(Dispatchers.Default) {
            val me = this.coroutineContext.job
            val outcome = try {
                AnalysisPipeline(EquityCalculator(), AnalysisSettings(st.iterations, range))
                    .analyze(GameState(hero, board, st.opponents, 1f)) { !me.isActive }
            } catch (e: IllegalArgumentException) {
                AnalysisOutcome(null, e.message)
            }
            if (me.isActive) _ui.update { it.copy(busy = false, analysis = outcome.analysis, message = outcome.skipReason) }
        }
    }
}
