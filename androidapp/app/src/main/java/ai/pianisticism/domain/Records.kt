package ai.pianisticism.domain

import java.time.LocalDateTime

/** 先生が記録する、1つの観点（崩れ・音楽性・工夫）に対する観察メモ。 */
data class ImprovementRequestNote(
    val type: ImprovementRequestType,
    val measureHint: String,
    val comment: String,
)

/** 先生付きレッスン1回の記録。「どの部分にどんなコメントをしたか」「重点箇所」を残す。 */
data class LessonRecord(
    val at: LocalDateTime,
    val durationMin: Int,
    val menuTitle: String,
    val improveNotes: List<ImprovementRequestNote>,
    val focusAreas: List<String>,
    val achievedTaskCount: Int,
    val finalMoodLabel: String,
    val summary: String,
)

/** 先生なしの自主練習1回の記録。 */
data class PracticeSession(
    val at: LocalDateTime,
    val minutes: Int,
    val score: Int,
    val note: String,
)
