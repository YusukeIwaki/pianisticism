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

/**
 * 先生なしの自主練習1回の記録 ＝ AI が自動整理する「練習日誌」。
 * 常時監視ではなく、会議の自動議事録に近い。生徒が主体で練習し、AI は書記・観察者として
 * 「何をどのくらいやったか」に加え「どこで詰まったか／本人の感覚／見てほしい箇所」まで残す。
 * レッスン開始時、先生役 AI はこの日誌を文脈として参照する。
 */
data class PracticeSession(
    val at: LocalDateTime,
    val pieceTitle: String,
    val minutes: Int,
    /** 練習方法（通し・部分・片手・ゆっくり・反復など）。 */
    val methods: List<PracticeKind>,
    /** AI 観測による気になる点（叱責ではなく観察メモ）。 */
    val observed: List<ImprovementRequestTarget>,
    /** AI が自動生成した練習日誌の本文。 */
    val journal: String,
    /** 本人メモ（不安・違和感・手応え）。日誌生成後に軽く追記・修正できる。 */
    val selfNote: String,
    /** 次回レッスンで「見てほしい」箇所（空可）。 */
    val wantsCheck: String,
    /** 簡易評価（将来の本物前提の参考値）。 */
    val score: Int,
)
