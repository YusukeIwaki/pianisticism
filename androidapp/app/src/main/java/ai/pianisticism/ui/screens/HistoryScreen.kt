package ai.pianisticism.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ai.pianisticism.data.AppGraph
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(onExit: () -> Unit) {
    val repo = AppGraph.repository
    val lessons by repo.lessonRecords.collectAsStateWithLifecycle()
    val sessions by repo.practiceSessions.collectAsStateWithLifecycle()
    val fmt = DateTimeFormatter.ofPattern("M/d HH:mm")

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("練習・レッスンの記録") },
                navigationIcon = { TextButton(onClick = onExit) { Text("← 戻る") } },
            )
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        ) {
            Text("先生付きレッスン", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            if (lessons.isEmpty()) {
                Text("まだありません。", style = MaterialTheme.typography.bodySmall)
            }
            lessons.asReversed().forEach { r ->
                Card(
                    Modifier.fillMaxWidth().padding(vertical = 5.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text("${r.at.format(fmt)} ・ ${r.durationMin}分 ・ ${r.menuTitle}", fontWeight = FontWeight.Bold)
                        Text("達成 ${r.achievedTaskCount} 件 ／ 先生の機嫌: ${r.finalMoodLabel}", style = MaterialTheme.typography.bodySmall)
                        if (r.improveNotes.isNotEmpty()) {
                            Text("指摘したこと:", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp))
                            r.improveNotes.forEach { n ->
                                Text("・${n.type.displayName}（${n.measureHint}）", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        if (r.focusAreas.isNotEmpty()) {
                            Text("重点箇所: " + r.focusAreas.joinToString("、"), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Text("自主練習の日誌", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            if (sessions.isEmpty()) {
                Text("まだありません。", style = MaterialTheme.typography.bodySmall)
            }
            sessions.asReversed().forEach { s ->
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Text("${s.at.format(fmt)} ・ ${s.minutes}分", fontWeight = FontWeight.Bold)
                        if (s.methods.isNotEmpty()) {
                            Text("方法: " + s.methods.joinToString("・") { it.label }, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(s.journal, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
                        if (s.selfNote.isNotBlank()) {
                            Text("本人メモ: ${s.selfNote}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
                        }
                        if (s.wantsCheck.isNotBlank()) {
                            Text("見てほしい: ${s.wantsCheck}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
