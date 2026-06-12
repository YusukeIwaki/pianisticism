package ai.pianisticism

import ai.pianisticism.domain.ImprovementRequestTarget
import ai.pianisticism.domain.ImprovementRequestType
import ai.pianisticism.domain.PracticeJournalInput
import ai.pianisticism.domain.PracticeKind
import ai.pianisticism.mock.MockPracticeJournalWriter
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalWriterTest {

    private val writer = MockPracticeJournalWriter()

    @Test
    fun journalMentionsPieceMinutesAndMethods() {
        val draft = writer.write(
            PracticeJournalInput(
                pieceTitle = "アラベスク",
                minutes = 20,
                methods = listOf(PracticeKind.HAND_SEPARATE, PracticeKind.SLOW_TEMPO),
                observed = emptyList(),
            )
        )
        assertTrue(draft.journal.contains("アラベスク"))
        assertTrue(draft.journal.contains("20"))
        assertTrue(draft.journal.contains(PracticeKind.HAND_SEPARATE.label))
    }

    @Test
    fun observedSuggestsWhereToBeChecked() {
        val draft = writer.write(
            PracticeJournalInput(
                pieceTitle = "ノクターン",
                minutes = 15,
                methods = listOf(PracticeKind.THROUGH_PLAY),
                observed = listOf(
                    ImprovementRequestTarget(ImprovementRequestType.MELODY_BURIED, 0.6f, "主題 / 全体"),
                ),
            )
        )
        assertTrue("気になった点に言及する", draft.journal.contains(ImprovementRequestType.MELODY_BURIED.displayName))
        assertFalse("見てほしい箇所の候補が出る", draft.suggestedWantsCheck.isBlank())
        assertTrue(draft.suggestedWantsCheck.contains("主題"))
    }

    @Test
    fun journalIsNeutralWhenNothingObserved() {
        val draft = writer.write(
            PracticeJournalInput("メヌエット", 10, emptyList(), emptyList())
        )
        assertTrue(draft.journal.contains("目立った崩れは記録されていません"))
        assertTrue(draft.suggestedWantsCheck.isBlank())
    }
}
