package ai.pianisticism.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ai.pianisticism.domain.ImprovementRequestTarget
import ai.pianisticism.ui.rememberVoiceSession

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelfPracticeScreen(onExit: () -> Unit, vm: SelfPracticeViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("自主練習") },
                navigationIcon = { TextButton(onClick = onExit) { Text("← 戻る") } },
            )
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        ) {
            if (!state.available) {
                Text("先に目標を設定してください。")
                return@Column
            }
            Text(state.pieceTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))

            when (state.phase) {
                SelfPracticePhase.IDLE -> IdleSection(state, vm)
                SelfPracticePhase.PRACTICING -> PracticingSection(state, vm)
                SelfPracticePhase.REVIEW -> ReviewSection(state, vm)
                SelfPracticePhase.SAVED -> SavedSection(onExit)
            }
        }
    }
}

@Composable
private fun MethodChips(state: SelfPracticeUiState, vm: SelfPracticeViewModel) {
    Text("やる/やった練習方法（任意）", style = MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SelfPracticeUiState.methodChoices.forEach { kind ->
            FilterChip(
                selected = kind in state.selectedMethods,
                onClick = { vm.toggleMethod(kind) },
                label = { Text(kind.label) },
            )
        }
    }
}

@Composable
private fun IdleSection(state: SelfPracticeUiState, vm: SelfPracticeViewModel) {
    Text(
        "先生はつきません。自分のペースでどうぞ。終わると AI が練習日誌を自動でまとめます（叱られません）。",
        style = MaterialTheme.typography.bodyMedium,
    )
    Spacer(Modifier.height(16.dp))
    MethodChips(state, vm)
    Spacer(Modifier.height(20.dp))
    Button(onClick = vm::start, modifier = Modifier.fillMaxWidth().height(54.dp)) {
        Text("練習を始める", style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun PracticingSection(state: SelfPracticeUiState, vm: SelfPracticeViewModel) {
    val mm = state.elapsedSec / 60
    val ss = state.elapsedSec % 60
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("%02d:%02d".format(mm, ss), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
        Text("タップ数 ${state.taps}", style = MaterialTheme.typography.labelMedium)
    }
    Spacer(Modifier.height(16.dp))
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
    MethodChips(state, vm)
    Spacer(Modifier.height(12.dp))
    OutlinedButton(onClick = vm::finish, modifier = Modifier.fillMaxWidth().height(50.dp)) {
        Text("練習を終える")
    }
}

private fun checkLabel(o: ImprovementRequestTarget): String =
    if (o.measureHint.isBlank()) o.type.displayName else "${o.measureHint}（${o.type.displayName}）"

@Composable
private fun ReviewSection(state: SelfPracticeUiState, vm: SelfPracticeViewModel) {
    // 音声メモ（任意）: 認識結果を本人メモに追記する。キーボード不要。
    val voice = rememberVoiceSession()
    val listening by voice.listening.collectAsStateWithLifecycle()
    val partial by voice.partial.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { voice.recognized.collect { vm.addVoiceMemo(it) } }

    Text("練習日誌（AIが自動作成）", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    Text("そのまま保存できます。必要なら軽く直すだけでOK。", style = MaterialTheme.typography.bodySmall)
    Spacer(Modifier.height(8.dp))

    // AI生成の本文（事前入力済み）。気が向いたら微修正できる程度。
    OutlinedTextField(
        value = state.journal,
        onValueChange = vm::updateJournal,
        modifier = Modifier.fillMaxWidth(),
        label = { Text("練習日誌（必要なら微修正）") },
        minLines = 2,
    )

    if (state.observed.isNotEmpty()) {
        Spacer(Modifier.height(12.dp))
        Text("気になった点（タップで「見てほしい」に指定）", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            state.observed.forEach { o ->
                val label = checkLabel(o)
                FilterChip(
                    selected = state.wantsCheck == label,
                    onClick = { vm.toggleWantsCheck(label) },
                    label = { Text(o.type.displayName) },
                )
            }
        }
        if (state.wantsCheck.isNotBlank()) {
            Text("→ 次回見てほしい: ${state.wantsCheck}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
    }

    Spacer(Modifier.height(12.dp))
    Text("音声メモ（任意）", style = MaterialTheme.typography.labelLarge)
    if (voice.available) {
        FilledTonalButton(
            onClick = { if (listening) voice.stopListening() else voice.startListening() },
        ) { Text(if (listening) "■ 停止" else "🎤 声でメモを追加") }
        if (listening || partial.isNotEmpty()) {
            Text(if (partial.isBlank()) "聞き取り中…" else partial, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    } else {
        Text("（この端末では音声入力を利用できません）", style = MaterialTheme.typography.bodySmall)
    }
    if (state.selfNote.isNotBlank()) {
        Card(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            Column(Modifier.padding(10.dp)) {
                Text("メモ: ${state.selfNote}", style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = vm::clearVoiceMemo) { Text("メモを消す") }
            }
        }
    }

    Spacer(Modifier.height(16.dp))
    Button(onClick = vm::save, modifier = Modifier.fillMaxWidth().height(50.dp)) {
        Text("練習日誌を記録する")
    }
    Spacer(Modifier.height(24.dp))
}

@Composable
private fun SavedSection(onExit: () -> Unit) {
    Text("練習日誌を保存しました。", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    Text(
        "次回レッスンで先生がこの記録を参照します（「前回の日誌では…」）。",
        style = MaterialTheme.typography.bodySmall,
    )
    Spacer(Modifier.height(16.dp))
    Button(onClick = onExit, modifier = Modifier.fillMaxWidth().height(50.dp)) {
        Text("ホームに戻る")
    }
}
