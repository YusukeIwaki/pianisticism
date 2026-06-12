package ai.pianisticism.domain

/** レッスン中の状態機械。docs の lesson 状態図に対応。 */
enum class LessonPhase {
    GREETING,        // 挨拶・会話
    GAP_ANALYSIS,    // ギャップ分析
    MENU_PROPOSAL,   // メニュー提示
    PRACTICING,      // 練習中
    FEEDBACK,        // 指摘・フィードバック
    DISCUSSION,      // ディスカッション
    SUMMARY,         // セッション要約
    ENDED,           // 終了
}

enum class Speaker { TEACHER, STUDENT, SYSTEM }

enum class MessageKind { TALK, DIAGNOSIS, MENU, INTERRUPT, ANGER, SYSTEM }

data class ChatMessage(
    val id: Long,
    val speaker: Speaker,
    val text: String,
    val kind: MessageKind = MessageKind.TALK,
)

/** 先生の機嫌 0(不機嫌)..1(上機嫌)。指摘を無視すると下がる。 */
@JvmInline
value class TeacherMood(val value: Float) {
    val label: String
        get() = when {
            value >= 0.75f -> "ご機嫌"
            value >= 0.5f -> "穏やか"
            value >= 0.3f -> "やや不満"
            else -> "怒り気味"
        }

    fun shift(delta: Float) = TeacherMood((value + delta).coerceIn(0f, 1f))

    companion object {
        val NEUTRAL = TeacherMood(0.7f)
    }
}

/** 先生に状況を渡して発話を得るための入力。 */
sealed interface CoachInput {
    data class Greeting(val piece: Piece?, val hasPlan: Boolean) : CoachInput

    /** 直近の自主練習日誌を文脈として参照する（「練習記録を見ると…」）。 */
    data class JournalReference(
        val pieceTitle: String,
        val minutes: Int,
        val methodsLabel: String,
        val wantsCheck: String,
    ) : CoachInput
    data class GapNarration(val gap: GapAnalysis) : CoachInput
    data class ProposeMenu(val menu: PracticeMenu) : CoachInput
    data class Interrupt(val target: ImprovementRequestTarget) : CoachInput
    data class IgnoredWarning(val consecutiveIgnores: Int, val target: ImprovementRequestTarget?) : CoachInput
    data class DiscussionReply(val userText: String, val lastTarget: ImprovementRequestTarget?) : CoachInput
    data class Feedback(val evaluation: Evaluation, val achieved: Boolean) : CoachInput
    data class FreeChat(val userText: String) : CoachInput
    data class Farewell(val achievedCount: Int, val moodLabel: String) : CoachInput
}

/** 先生の1ターン。suggestedReplies はユーザの返信候補（音声/タップ）。 */
data class CoachTurn(
    val text: String,
    val kind: MessageKind = MessageKind.TALK,
    val suggestedReplies: List<String> = emptyList(),
    val moodDelta: Float = 0f,
)
