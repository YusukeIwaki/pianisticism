package ai.pianisticism.domain

import java.time.LocalDate

/* =========================================================================
 * 教える側・教わる側のスタイル
 * ========================================================================= */

/** 先生の人格（指導スタイル）。プロトタイプの対話・計画・指摘の振る舞いを左右する。 */
enum class TeacherStyle(
    val displayName: String,
    val tagline: String,
    /** 練習中に演奏を止めて指摘する積極性 (0..1)。 */
    val interruptEagerness: Float,
    /** 指摘を無視されたときに機嫌が下がりやすさ (0..1)。 */
    val angerSensitivity: Float,
    /** 早期から通し練習を好む度合い (0..1)。高いほど中間目標が前倒し。 */
    val throughPlayBias: Float,
    /** ハノン・チェルニーなど基礎練習を重視する度合い (0..1)。 */
    val basicsBias: Float,
) {
    SPARTAN("スパルタ先生", "妥協を許さず、崩れは即指摘", 0.85f, 0.8f, 0.35f, 0.7f),
    WARM("寄り添い先生", "励ましながら一歩ずつ", 0.35f, 0.2f, 0.4f, 0.45f),
    THEORIST("理論派先生", "なぜそうなるかを丁寧に説明", 0.55f, 0.4f, 0.3f, 0.6f),
    PRAGMATIST("実践派先生", "早めに通して曲を仕上げる", 0.5f, 0.45f, 0.8f, 0.25f),
}

/** ユーザがどう教わりたいか（学習の方針）。 */
enum class LearningFocus(val displayName: String, val description: String) {
    BALANCED("バランス重視", "基礎と曲をバランス良く"),
    BASICS_FIRST("基礎固め重視", "ハノン・チェルニーなど土台から"),
    SONG_FIRST("曲優先", "弾きたい曲を中心に進めたい"),
}

/* =========================================================================
 * 曲とその分析（IMSLP 取得 → テクニカル要素抽出 を想定）
 * ========================================================================= */

enum class TechniqueKind(val label: String) {
    SCALE_RUN("速い音階"),
    LEAP("跳躍"),
    CHORDS("重音・和音"),
    PEDAL("ペダリング"),
    POLYPHONY("声部の弾き分け"),
    ORNAMENT("装飾音・トリル"),
    HAND_CROSS("手の交差"),
    DYNAMICS("強弱の作り込み"),
    RHYTHM("リズムの安定"),
}

/** 曲の難所（テクニカル要素）。どの小節付近に何の課題があるか。 */
data class TechnicalElement(
    val kind: TechniqueKind,
    val measureHint: String,
    val description: String,
)

/** 曲の構造上の区切り。繰り返しの有無を持つ（4分の曲が半分で2分弾けるとは限らない）。 */
data class Section(
    val index: Int,
    val label: String,
    val measures: IntRange,
    val hasRepeat: Boolean,
    val techniques: List<TechnicalElement>,
)

/** IMSLP から取得した想定の楽曲。`analyzed` が true になって初めて先生が教えられる。 */
data class Piece(
    val id: String,
    val title: String,
    val composer: String,
    /** 難易度 1(易) .. 5(難) */
    val difficulty: Int,
    val totalMeasures: Int,
    val approxDurationSec: Int,
    val sections: List<Section>,
    val analyzed: Boolean = false,
) {
    val techniqueCount: Int get() = sections.sumOf { it.techniques.size }
}

/* =========================================================================
 * 目標と計画
 * ========================================================================= */

data class Goal(
    val piece: Piece,
    val deadline: LocalDate,
    val teacherStyle: TeacherStyle,
    val focus: LearningFocus,
    val startedOn: LocalDate,
) {
    fun daysLeft(today: LocalDate): Long =
        java.time.temporal.ChronoUnit.DAYS.between(today, deadline).coerceAtLeast(0)
}

enum class PhaseKind(val label: String) {
    FOUNDATION("前半: 基礎・部分練習"),
    POLISH("後半: 通し・雰囲気調整"),
}

data class Milestone(
    val date: LocalDate,
    val description: String,
)

data class PlanPhase(
    val kind: PhaseKind,
    val start: LocalDate,
    val end: LocalDate,
    val summary: String,
    val taskKinds: List<PracticeKind>,
    val milestones: List<Milestone>,
)

/** 計画。多くの先生は全体期間の半分の時期に「一通り弾ける」ことを目指す（midpoint）。 */
data class Plan(
    val goal: Goal,
    val createdOn: LocalDate,
    val midpoint: LocalDate,
    val phases: List<PlanPhase>,
) {
    val allMilestones: List<Milestone> get() = phases.flatMap { it.milestones }.sortedBy { it.date }
}

/* =========================================================================
 * 現状（熟練度）と ギャップ分析
 * ========================================================================= */

/** 現状観測の結果（プロトタイプではモックが生成）。各値 0..1。 */
data class ProficiencySnapshot(
    val overall: Float,
    val perSection: Map<Int, Float>,
    val tempoAchievedPct: Float,
    val handsSeparateReady: Boolean,
    val throughPlayReady: Boolean,
    val takenOn: LocalDate,
)

data class SkillGap(
    val label: String,
    val target: Float,
    val current: Float,
    val priority: Int,
) {
    val gap: Float get() = (target - current).coerceAtLeast(0f)
}

data class GapAnalysis(
    val summary: String,
    val gaps: List<SkillGap>,
    val recommendedMenu: PracticeMenu,
)

/* =========================================================================
 * 練習メニュー
 * ========================================================================= */

enum class PracticeKind(val label: String) {
    BASICS("基礎練習 (ハノン/チェルニー)"),
    HAND_SEPARATE("片手練習"),
    SECTION_LOOP("部分のループ練習"),
    SLOW_TEMPO("ゆっくりテンポ"),
    RHYTHM_VARIATION("リズム変奏"),
    THROUGH_PLAY("通し練習"),
    EXPRESSION("表現・雰囲気作り"),
}

data class PracticeTask(
    val kind: PracticeKind,
    val title: String,
    val instruction: String,
    val targetSectionIndex: Int? = null,
    val estimatedMinutes: Int = 5,
) {
    var done: Boolean = false
}

data class PracticeMenu(
    val title: String,
    val rationale: String,
    val tasks: List<PracticeTask>,
) {
    val estimatedMinutes: Int get() = tasks.sumOf { it.estimatedMinutes }
}
