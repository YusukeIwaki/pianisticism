package ai.pianisticism.domain

/**
 * 自主練習の「書記・観察者」役。先生（`AiCoach`）とは別の、人格を持たない記録係。
 * 自主練習の終了時に、活動内容とAI観測から**練習日誌**の下書きを自動生成する。
 * 叱責や採点ではなく中立な記録に徹する（会議の自動議事録に近い）。
 *
 * - プロトタイプ: [ai.pianisticism.mock.MockPracticeJournalWriter]
 * - 本番: LLM 等に差し替え
 */
interface PracticeJournalWriter {
    fun write(input: PracticeJournalInput): PracticeJournalDraft
}

data class PracticeJournalInput(
    val pieceTitle: String,
    val minutes: Int,
    val methods: List<PracticeKind>,
    val observed: List<ImprovementRequestTarget>,
)

/** 自動生成された日誌の下書き。生徒が最後に軽く確認・追記・修正する前提。 */
data class PracticeJournalDraft(
    val journal: String,
    /** 「見てほしい箇所」の候補（観測から推定。空可）。 */
    val suggestedWantsCheck: String,
)
