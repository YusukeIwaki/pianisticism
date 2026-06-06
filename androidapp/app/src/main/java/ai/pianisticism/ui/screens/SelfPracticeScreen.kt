package ai.pianisticism.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelfPracticeScreen(onExit: () -> Unit, vm: SelfPracticeViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("自主練習") },
                navigationIcon = { TextBack(onExit) },
            )
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!state.available) {
                Text("先に目標を設定してください。")
                return@Column
            }
            Text(state.pieceTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("先生はつきません。自分のペースでどうぞ。", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(16.dp))

            val mm = state.elapsedSec / 60
            val ss = state.elapsedSec % 60
            Text(
                "%02d:%02d".format(mm, ss),
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold,
            )
            Text("タップ数 ${state.taps}", style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(16.dp))

            if (state.finished) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("お疲れさまでした", fontWeight = FontWeight.Bold)
                        state.result?.let { e ->
                            Text("スコア: ${e.score}", style = MaterialTheme.typography.titleMedium)
                            e.targets.forEach { f ->
                                Text("・${f.type.displayName}（${(f.degree * 100).toInt()}%）", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Text(state.note, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Button(onClick = onExit, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                    Text("ホームに戻る")
                }
            } else if (state.practicing) {
                Card(
                    onClick = vm::tap,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondary),
                    modifier = Modifier.fillMaxWidth().height(140.dp),
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            "🎹 タップして弾く",
                            color = MaterialTheme.colorScheme.onSecondary,
                            textAlign = TextAlign.Center,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = vm::finish, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                    Text("練習を終える")
                }
            } else {
                Button(onClick = vm::start, modifier = Modifier.fillMaxWidth().height(54.dp)) {
                    Text("練習を始める", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun TextBack(onExit: () -> Unit) {
    androidx.compose.material3.TextButton(onClick = onExit) { Text("← 戻る") }
}
