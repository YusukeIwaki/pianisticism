package ai.pianisticism.mock

import ai.pianisticism.domain.PracticeJournalDraft
import ai.pianisticism.domain.PracticeJournalInput
import ai.pianisticism.domain.PracticeJournalWriter

/**
 * モックの練習日誌ライター。中立な書記の語り口でテンプレ生成する（叱責・採点をしない）。
 * 本番では LLM に差し替え、録音テイクや本人発話も材料にできる。
 */
class MockPracticeJournalWriter : PracticeJournalWriter {
    override fun write(input: PracticeJournalInput): PracticeJournalDraft {
        val methodsLabel = if (input.methods.isEmpty()) "練習" else input.methods.joinToString("・") { it.label }
        val top = input.observed.maxByOrNull { it.degree }

        val journal = buildString {
            append("「${input.pieceTitle}」を約${input.minutes}分。")
            append("方法は${methodsLabel}。")
            if (top != null) {
                append("記録上は「${top.type.displayName}」が気になりました")
                if (top.measureHint.isNotBlank()) append("（${top.measureHint} 付近）")
                append("。")
            } else {
                append("目立った崩れは記録されていません。")
            }
        }

        val suggested = input.observed
            .firstOrNull { it.measureHint.isNotBlank() }
            ?.let { "${it.measureHint}（${it.type.displayName}）" }
            ?: ""

        return PracticeJournalDraft(journal = journal, suggestedWantsCheck = suggested)
    }
}
