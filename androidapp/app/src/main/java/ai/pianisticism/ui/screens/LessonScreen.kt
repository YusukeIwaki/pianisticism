package ai.pianisticism.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ai.pianisticism.ui.components.ChatBubble
import ai.pianisticism.ui.components.MoodChip
import ai.pianisticism.ui.components.SuggestionRow
import ai.pianisticism.ui.rememberVoiceSession

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LessonScreen(onExit: () -> Unit, vm: LessonViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val voice = rememberVoiceSession()
    val listState = rememberLazyListState()

    val listening by voice.listening.collectAsStateWithLifecycle()
    val partial by voice.partial.collectAsStateWithLifecycle()
    val outputEnabled by voice.outputEnabled.collectAsStateWithLifecycle()

    // レッスン中はマイクを常時オン（連続音声認識）。mute トグルで一時停止できる。
    var micOn by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(Unit) { vm.startIfNeeded() }
    LaunchedEffect(Unit) { vm.speak.collect { voice.speak(it) } }
    LaunchedEffect(Unit) { voice.recognized.collect { vm.onUserText(it) } }
    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) listState.animateScrollToItem(state.messages.lastIndex)
    }
    // セッション開始〜終了の間、連続聴き取りを維持（終了/ミュートで停止）。
    LaunchedEffect(state.ended, micOn) {
        voice.setContinuousListening(micOn && !state.ended)
    }

    // 戻る操作も誤終了防止のため確認ダイアログ経由にする。
    BackHandler(enabled = !state.ended) { vm.requestEndLesson() }

    val onMicToggle: () -> Unit = { micOn = !micOn }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(state.teacherName.ifEmpty { "レッスン" }, style = MaterialTheme.typography.titleMedium)
                        if (state.pieceTitle.isNotEmpty()) {
                            Text(state.pieceTitle, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                },
                actions = {
                    MoodChip(state.mood.label)
                    Spacer(Modifier.padding(end = 6.dp))
                    Text("音声", style = MaterialTheme.typography.labelSmall)
                    Switch(checked = outputEnabled, onCheckedChange = voice::setOutputEnabled)
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                ),
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp),
            ) {
                items(state.messages, key = { it.id }) { ChatBubble(it) }
            }

            if (state.ended) {
                EndedFooter(onExit)
                return@Column
            }

            HorizontalDivider()

            // 演奏中は演奏パッドを表示。指摘への返信候補/会話入力は常に表示する
            // （指摘されても叩き続ければ「無視」、返信すれば応答/反論になる）。
            if (state.practiceActive) {
                PracticePad(
                    progress = state.practiceProgress,
                    taskTitle = state.currentTask?.title ?: "練習中",
                    interrupted = state.pendingTarget != null,
                    onTap = vm::onPracticeTap,
                    onDone = vm::onPracticeDone,
                )
            }

            if (voice.available && micOn && (listening || partial.isNotEmpty())) {
                ListeningBanner(partial)
            }
            SuggestionRow(state.suggestedReplies, onClick = vm::onSuggestedReply)
            InputRow(
                onSend = vm::onUserText,
                micOn = micOn,
                listening = listening,
                onMicToggle = onMicToggle,
                speechAvailable = voice.available,
            )

            TextButton(onClick = vm::requestEndLesson, modifier = Modifier.fillMaxWidth()) {
                Text("レッスン終了")
            }
        }
    }

    if (state.showEndConfirm) {
        AlertDialog(
            onDismissRequest = vm::dismissEndConfirm,
            title = { Text("レッスンを終了しますか?") },
            text = { Text("今回の練習内容と先生のコメントは記録に保存されます。") },
            confirmButton = { TextButton(onClick = vm::confirmEndLesson) { Text("終了する") } },
            dismissButton = { TextButton(onClick = vm::dismissEndConfirm) { Text("続ける") } },
        )
    }

    if (state.showInactivityPrompt) {
        AlertDialog(
            onDismissRequest = vm::dismissInactivity,
            title = { Text("練習が止まっているようです") },
            text = { Text("3分以上、練習している様子がありません。レッスンを終了しますか?") },
            confirmButton = { TextButton(onClick = vm::confirmInactivityEnd) { Text("終了する") } },
            dismissButton = { TextButton(onClick = vm::dismissInactivity) { Text("まだ続ける") } },
        )
    }
}

@Composable
private fun PracticePad(
    progress: Float,
    taskTitle: String,
    interrupted: Boolean,
    onTap: () -> Unit,
    onDone: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(12.dp)) {
        Text("演奏中: $taskTitle", style = MaterialTheme.typography.labelMedium)
        if (interrupted) {
            Text(
                "先生が指摘しています。返信するか、叩き続けると無視になります。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        )
        Card(
            onClick = onTap,
            colors = CardDefaults.cardColors(
                containerColor = if (interrupted) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.secondary,
            ),
            modifier = Modifier.fillMaxWidth().height(88.dp),
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "🎹 タップして弾く\n(タップ＝弾いている合図)",
                    color = MaterialTheme.colorScheme.onSecondary,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        OutlinedButton(
            onClick = onDone,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        ) { Text("弾き終えた / 止めて確認") }
    }
}

@Composable
private fun ListeningBanner(partial: String) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(10.dp).background(MaterialTheme.colorScheme.error, CircleShape))
        Text(
            if (partial.isBlank()) "聞き取り中…" else partial,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun InputRow(
    onSend: (String) -> Unit,
    micOn: Boolean,
    listening: Boolean,
    onMicToggle: () -> Unit,
    speechAvailable: Boolean,
) {
    var text by rememberSaveable { mutableStateOf("") }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (speechAvailable) {
            // レッスン中は常時オン。タップでミュート/解除。
            FilledTonalButton(onClick = onMicToggle) {
                Text(if (!micOn) "🔇" else if (listening) "🎤…" else "🎤")
            }
        }
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.weight(1f),
            placeholder = { Text("先生に話す / 入力") },
            maxLines = 3,
        )
        Button(
            onClick = {
                if (text.isNotBlank()) {
                    onSend(text)
                    text = ""
                }
            },
        ) { Text("送信") }
    }
}

@Composable
private fun EndedFooter(onExit: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        HorizontalDivider(Modifier.padding(bottom = 12.dp))
        Text("レッスンを終了しました。記録に保存しました。", style = MaterialTheme.typography.bodyMedium)
        Button(
            onClick = onExit,
            modifier = Modifier.fillMaxWidth().height(50.dp).padding(top = 12.dp),
        ) { Text("ホームに戻る") }
    }
}
