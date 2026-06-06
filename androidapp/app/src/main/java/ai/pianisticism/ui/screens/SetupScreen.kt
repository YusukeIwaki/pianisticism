package ai.pianisticism.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ai.pianisticism.data.AppGraph
import ai.pianisticism.domain.Goal
import ai.pianisticism.domain.LearningFocus
import ai.pianisticism.domain.TeacherStyle
import ai.pianisticism.mock.MockLibrary
import java.time.LocalDate

private data class DeadlineOption(val label: String, val days: Long)

private val deadlineOptions = listOf(
    DeadlineOption("2週間", 14),
    DeadlineOption("1ヶ月", 30),
    DeadlineOption("2ヶ月", 60),
    DeadlineOption("3ヶ月", 90),
    DeadlineOption("半年", 180),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupScreen(onStarted: () -> Unit) {
    var pieceId by rememberSaveable { mutableStateOf(MockLibrary.pieces.first().id) }
    var deadlineIdx by rememberSaveable { mutableIntStateOf(2) }
    var styleName by rememberSaveable { mutableStateOf(TeacherStyle.WARM.name) }
    var focusName by rememberSaveable { mutableStateOf(LearningFocus.BALANCED.name) }

    Scaffold(topBar = { TopAppBar(title = { Text("レッスンの設定") }) }) { pad ->
        Column(
            Modifier
                .padding(pad)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            SectionTitle("① いつまでに、なんの曲を弾けるようになりたい?")
            MockLibrary.pieces.forEach { piece ->
                SelectableCard(selected = piece.id == pieceId, onClick = { pieceId = piece.id }) {
                    Text(piece.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${piece.composer} ・ 難易度 ${"★".repeat(piece.difficulty)} ・ 約${piece.approxDurationSec / 60}分 ・ ${piece.totalMeasures}小節",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "難所: " + piece.sections.flatMap { it.techniques }.joinToString("、") { it.kind.label }
                            .ifEmpty { "なし" },
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            SectionTitle("締切")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                deadlineOptions.forEachIndexed { i, opt ->
                    FilterChip(
                        selected = i == deadlineIdx,
                        onClick = { deadlineIdx = i },
                        label = { Text(opt.label) },
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            SectionTitle("② どんなスタイルで教わりたい?")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LearningFocus.entries.forEach { f ->
                    FilterChip(
                        selected = f.name == focusName,
                        onClick = { focusName = f.name },
                        label = { Text(f.displayName) },
                    )
                }
            }
            Text(
                LearningFocus.valueOf(focusName).description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )

            Spacer(Modifier.height(12.dp))
            SectionTitle("③ 先生のスタイル")
            Column(Modifier.selectableGroup()) {
                TeacherStyle.entries.forEach { style ->
                    SelectableCard(selected = style.name == styleName, onClick = { styleName = style.name }) {
                        Text(style.displayName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Text(style.tagline, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    val piece = MockLibrary.byId(pieceId) ?: return@Button
                    val today = LocalDate.now()
                    AppGraph.repository.startGoal(
                        Goal(
                            piece = piece,
                            deadline = today.plusDays(deadlineOptions[deadlineIdx].days),
                            teacherStyle = TeacherStyle.valueOf(styleName),
                            focus = LearningFocus.valueOf(focusName),
                            startedOn = today,
                        )
                    )
                    onStarted()
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Text("計画を作る", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}

@Composable
private fun SelectableCard(
    selected: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
    OutlinedCard(
        onClick = onClick,
        border = border ?: CardDefaults.outlinedCardBorder(),
        colors = CardDefaults.outlinedCardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surface,
        ),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    ) {
        Column(Modifier.padding(12.dp)) { content() }
    }
}
