package com.pokerassistant.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pokerassistant.engine.Analysis
import com.pokerassistant.engine.Cards
import com.pokerassistant.engine.HandEvaluator
import com.pokerassistant.engine.HandRange

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) { AppScreen() }
            }
        }
    }
}

private val SUIT_SYMBOLS = arrayOf("♣", "♦", "♥", "♠")
private val CATEGORY_VN = arrayOf("Mậu thầu", "Một đôi", "Hai đôi", "Sám cô", "Sảnh", "Thùng", "Cù lũ", "Tứ quý", "Thùng phá sảnh")

private fun cardText(c: Int): String {
    val r = Cards.rank(c)
    val rank = if (Cards.RANKS[r] == 'T') "10" else Cards.RANKS[r].toString()
    return rank + SUIT_SYMBOLS[Cards.suit(c)]
}

private fun suitColor(c: Int): Color =
    if (Cards.suit(c) == 1 || Cards.suit(c) == 2) Color(0xFFD32F2F) else Color(0xFF212121)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppScreen(vm: MainViewModel = viewModel()) {
    val ui by vm.ui.collectAsState()
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Poker Equity Assistant", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        ResultCard(ui)

        SlotsRow(ui.slots, vm::clearSlot)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = vm::clearAll) { Text("Xoá hết") }
            OutlinedButton(onClick = vm::deal) { Text("Chia ngẫu nhiên (mô phỏng)") }
        }
        Text("Chạm lá bài để thêm vào ô trống đầu tiên. Chạm ô bài ở trên để xoá.", fontSize = 12.sp, color = Color.Gray)

        CardPicker(ui.slots, vm::tapCard)

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Số đối thủ", Modifier.weight(1f))
            OutlinedButton(onClick = { vm.setOpponents(ui.opponents - 1) }) { Text("−") }
            Text("${ui.opponents}", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            OutlinedButton(onClick = { vm.setOpponents(ui.opponents + 1) }) { Text("+") }
        }

        Text("Khoảng bài đối thủ (Hand Range)", fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((name, value) in HandRange.PRESETS) {
                FilterChip(selected = ui.rangeText == value, onClick = { vm.setRange(value) }, label = { Text(name) })
            }
        }
        OutlinedTextField(
            value = ui.rangeText,
            onValueChange = vm::setRange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Range tuỳ chỉnh, vd: 77+, ATs+, KQo") },
            isError = ui.rangeError != null,
            supportingText = { ui.rangeError?.let { Text(it) } },
            singleLine = true,
        )

        Text("Độ chính xác mô phỏng", fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((n, label) in listOf(5_000 to "Nhanh", 20_000 to "Chuẩn", 100_000 to "Chính xác")) {
                FilterChip(selected = ui.iterations == n, onClick = { vm.setIterations(n) }, label = { Text("$label ($n)") })
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SlotsRow(slots: List<Int?>, onClear: (Int) -> Unit) {
    val labels = listOf("Tay", "Tay", "Flop", "Flop", "Flop", "Turn", "River")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        slots.forEachIndexed { i, c ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(labels[i], fontSize = 10.sp, color = Color.Gray)
                Box(
                    Modifier.fillMaxWidth().height(56.dp)
                        .border(1.dp, if (i < 2) Color(0xFF1976D2) else Color.Gray, RoundedCornerShape(8.dp))
                        .clickable(enabled = c != null) { onClear(i) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (c != null) Text(cardText(c), color = suitColor(c), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    else Text("·", color = Color.LightGray)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardPicker(slots: List<Int?>, onPick: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (s in 3 downTo 0) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (r in 12 downTo 0) {
                    val c = Cards.make(r, s)
                    val used = c in slots
                    Box(
                        Modifier.size(width = 42.dp, height = 38.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (used) Color(0xFFE0E0E0) else Color(0xFFF1F1F1))
                            .clickable(enabled = !used) { onPick(c) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(cardText(c), color = if (used) Color.LightGray else suitColor(c), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultCard(ui: UiState) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (ui.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            val a: Analysis? = ui.analysis
            when {
                ui.rangeError != null -> Text("Range không hợp lệ", color = MaterialTheme.colorScheme.error)
                a != null -> {
                    val e = a.equity
                    val idx = HandEvaluator.CATEGORY_NAMES.indexOf(e.handName)
                    Text("Bài hiện tại: ${CATEGORY_VN.getOrElse(idx) { e.handName }}", fontWeight = FontWeight.SemiBold)
                    StatRow("Thắng", e.win, Color(0xFF2E7D32))
                    StatRow("Hòa", e.tie, Color(0xFFF9A825))
                    StatRow("Thua", e.loss, Color(0xFFC62828))
                    Text("Equity %.1f%% (sai số ±%.1f%%, %d lần mô phỏng)".format(e.equity * 100, e.marginOfError * 100, e.iterations), fontSize = 12.sp)
                    a.improvement?.let {
                        Text("Cải thiện bài: lá kế %.0f%%, hết River %.0f%%".format(it.nextCard * 100, it.byRiver * 100), fontSize = 13.sp)
                    }
                    Text("Độ tin cậy dữ liệu: 100% (nhập tay)", fontSize = 12.sp, color = Color.Gray)
                }
                else -> Text(ui.message ?: "", color = Color.Gray)
            }
            if (a != null && ui.message != null) Text(ui.message, color = Color.Gray, fontSize = 12.sp)
        }
    }
}

@Composable
private fun StatRow(label: String, p: Double, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, Modifier.width(44.dp))
        LinearProgressIndicator(progress = { p.toFloat() }, modifier = Modifier.weight(1f).height(10.dp), color = color)
        Text("%.1f%%".format(p * 100), Modifier.width(56.dp), fontWeight = FontWeight.Bold)
    }
}
