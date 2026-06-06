package ai.pianisticism.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ai.pianisticism.data.AppGraph
import ai.pianisticism.domain.GapAnalyzer
import ai.pianisticism.domain.currentPhase
import ai.pianisticism.domain.timelineProgress
import ai.pianisticism.ui.components.LabeledProgress
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onStartLesson: () -> Unit,
    onSelfPractice: () -> Unit,
    onOpenPlan: () -> Unit,
    onOpenHistory: () -> Unit,
) {
    val repo = AppGraph.repository
    val goal by repo.goal.collectAsStateWithLifecycle()
    val plan by repo.plan.collectAsStateWithLifecycle()
    val practiceSessions by repo.practiceSessions.collectAsStateWithLifecycle()
    val lessonRecords by repo.lessonRecords.collectAsStateWithLifecycle()
    val today = LocalDate.now()
    val fmt = remember { DateTimeFormatter.ofPattern("M/d") }

    val proficiency = remember(practiceSessions.size, lessonRecords.size, goal) {
        repo.currentProficiency(today)
    }
    val gap = remember(proficiency, plan) {
        if (plan != null && proficiency != null) GapAnalyzer.analyze(plan!!, proficiency, today) else null
    }

    Scaffold(topBar = { TopAppBar(title = { Text("Pianisticism") }) }) { pad ->
        Column(
            Modifier
                .padding(pad)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            val g = goal
            if (g == null) {
                Text("まだ目標が設定されていません。")
                return@Column
            }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("目標", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Text(
                        "${g.piece.title}（${g.piece.composer}）",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text("締切まで あと ${g.daysLeft(today)} 日（${g.deadline.format(fmt)}）")
                    Text("先生: ${g.teacherStyle.displayName} ／ 方針: ${g.focus.displayName}")
                    plan?.let { p ->
                        Spacer(Modifier.height(8.dp))
                        LabeledProgress("計画の進捗（時間軸）", p.timelineProgress(today))
                        Text(
                            "中間目標（一通り弾ける）: ${p.midpoint.format(fmt)} ／ いまは「${p.currentPhase(today).kind.label}」",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            proficiency?.let { prof ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("現状（観測のモック）", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        LabeledProgress("全体の完成度", prof.overall)
                        g.piece.sections.forEach { sec ->
                            LabeledProgress(sec.label, prof.perSection[sec.index] ?: 0f)
                        }
                        Text(
                            buildString {
                                append(if (prof.handsSeparateReady) "片手OK" else "片手これから")
                                append(" ／ ")
                                append(if (prof.throughPlayReady) "通し練習OK" else "通しはまだ早い")
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            gap?.let { ga ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("今日のおすすめ", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(ga.recommendedMenu.title, fontWeight = FontWeight.Bold)
                        Text(ga.recommendedMenu.rationale, style = MaterialTheme.typography.bodySmall)
                        ga.recommendedMenu.tasks.forEach { t ->
                            Text("・${t.title}（${t.estimatedMinutes}分）", style = MaterialTheme.typography.bodyMedium)
                        }
                        Text(
                            "合計 約${ga.recommendedMenu.estimatedMinutes}分",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onStartLesson,
                modifier = Modifier.fillMaxWidth().height(54.dp),
            ) { Text("レッスン開始", style = MaterialTheme.typography.titleMedium) }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onSelfPractice,
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) { Text("自主練習する") }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onOpenPlan, modifier = Modifier.weight(1f)) { Text("計画を見る") }
                OutlinedButton(onClick = onOpenHistory, modifier = Modifier.weight(1f)) {
                    Text("記録 (${practiceSessions.size + lessonRecords.size})")
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
