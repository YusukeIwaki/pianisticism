package ai.pianisticism.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ai.pianisticism.domain.ChatMessage
import ai.pianisticism.domain.MessageKind
import ai.pianisticism.domain.Speaker

@Composable
fun LabeledProgress(
    label: String,
    value: Float,
    modifier: Modifier = Modifier,
    trailing: String? = null,
) {
    Column(modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text(trailing ?: "${(value * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
        }
        LinearProgressIndicator(
            progress = { value.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
        )
    }
}

@Composable
fun ChatBubble(message: ChatMessage) {
    val isStudent = message.speaker == Speaker.STUDENT
    val isSystem = message.speaker == Speaker.SYSTEM
    val alignment = when {
        isSystem -> Alignment.CenterHorizontally
        isStudent -> Alignment.End
        else -> Alignment.Start
    }
    val bubbleColor = when {
        isSystem -> MaterialTheme.colorScheme.surfaceVariant
        message.kind == MessageKind.INTERRUPT || message.kind == MessageKind.ANGER ->
            MaterialTheme.colorScheme.errorContainer
        message.kind == MessageKind.MENU || message.kind == MessageKind.DIAGNOSIS ->
            MaterialTheme.colorScheme.tertiaryContainer
        isStudent -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val textColor = when {
        isStudent && !isSystem && message.kind == MessageKind.TALK -> MaterialTheme.colorScheme.onPrimary
        message.kind == MessageKind.INTERRUPT || message.kind == MessageKind.ANGER ->
            MaterialTheme.colorScheme.onErrorContainer
        message.kind == MessageKind.MENU || message.kind == MessageKind.DIAGNOSIS ->
            MaterialTheme.colorScheme.onTertiaryContainer
        isStudent -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Box(Modifier.fillMaxWidth(), contentAlignment = alignmentToBox(alignment)) {
            Surface(
                color = bubbleColor,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.widthIn(max = 320.dp),
            ) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    if (!isStudent && !isSystem) {
                        Text(
                            "先生",
                            style = MaterialTheme.typography.labelSmall,
                            color = textColor.copy(alpha = 0.7f),
                        )
                    }
                    Text(message.text, color = textColor, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

private fun alignmentToBox(h: Alignment.Horizontal): Alignment = when (h) {
    Alignment.End -> Alignment.CenterEnd
    Alignment.CenterHorizontally -> Alignment.Center
    else -> Alignment.CenterStart
}

@Composable
fun SuggestionRow(replies: List<String>, onClick: (String) -> Unit) {
    if (replies.isEmpty()) return
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        replies.forEach { r ->
            SuggestionChip(onClick = { onClick(r) }, label = { Text(r) })
        }
    }
}

@Composable
fun MoodChip(label: String) {
    val color = when (label) {
        "怒り気味" -> MaterialTheme.colorScheme.error
        "やや不満" -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.secondary
    }
    Surface(color = color.copy(alpha = 0.15f), shape = RoundedCornerShape(50)) {
        Text(
            "先生: $label",
            color = color,
            fontWeight = FontWeight.Medium,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}
