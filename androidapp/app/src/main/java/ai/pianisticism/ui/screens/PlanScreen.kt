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
fun PlanScreen(onExit: () -> Unit) {
    val repo = AppGraph.repository
    val plan by repo.plan.collectAsStateWithLifecycle()
    val fmt = DateTimeFormatter.ofPattern("M/d")

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("計画") },
                navigationIcon = { TextButton(onClick = onExit) { Text("← 戻る") } },
            )
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        ) {
            val p = plan
            if (p == null) {
                Text("計画がありません。")
                return@Column
            }
            Text(
                "${p.goal.piece.title} を ${p.goal.deadline.format(fmt)} までに",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text("先生のスタイルに合わせ、中間目標（一通り弾ける）を ${p.midpoint.format(fmt)} に設定しました。")

            Spacer(Modifier.height(12.dp))
            p.phases.forEach { phase ->
                Card(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Column(Modifier.padding(14.dp)) {
                        Text(phase.kind.label, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                        Text("${phase.start.format(fmt)} 〜 ${phase.end.format(fmt)}", style = MaterialTheme.typography.labelMedium)
                        Text(phase.summary, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 4.dp))
                        Text("練習の種類: " + phase.taskKinds.joinToString("、") { it.label }, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(6.dp))
                        phase.milestones.forEach { m ->
                            Text("◆ ${m.date.format(fmt)}  ${m.description}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text("曲の構造と難所", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            p.goal.piece.sections.forEach { sec ->
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Text(
                            sec.label + if (sec.hasRepeat) "（繰り返しあり）" else "",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        sec.techniques.forEach { t ->
                            Text("・[${t.kind.label}] ${t.measureHint}: ${t.description}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
