package ai.pianisticism.domain

/**
 * マイクで聴き取ったピアノ演奏の PCM 音声。モノラル float（-1..1）。
 * equals/hashCode を samples に依存させないため data class にしない。
 */
class AudioClip(
    val samples: FloatArray,
    val sampleRateHz: Int,
) {
    val durationSec: Float get() = samples.size.toFloat() / sampleRateHz
}

/**
 * マイクで聴き取ったピアノ演奏の生データを表す抽象。
 * 現在の想定では入力は MIDI ではなく「マイク入力でピアノ演奏を聴くだけ」。
 * 本番では AudioRecord がリングバッファに録りためた直近の PCM を [audio] に入れて返し、
 * オンセット/ピッチ解析（ai.pianisticism.analysis）にかける。
 * モック [ai.pianisticism.mock.MockMusicPerformanceInputSource] は audio = null のまま
 * seed ベースの合成データを返す。
 */
data class PerformanceCapture(
    val durationSec: Int,
    /** 検出した発音（オンセット）数の目安。 */
    val noteCount: Int,
    val seed: Long,
    /** 実マイク入力の PCM。null ならモック経路（seed ベース）で特徴量を作る。 */
    val audio: AudioClip? = null,
)

/** 特徴量抽出・評価・対話生成に共通で渡す文脈。 */
data class PracticeContext(
    val piece: Piece?,
    val task: PracticeTask?,
    val teacherStyle: TeacherStyle,
    val attempt: Int,
    /** これまでの熟練度 0..1。回数を重ねるほど崩れが減る、を表現するのに使う。 */
    val priorProficiency: Float,
)

/* ---- 差し替え可能なモック層のインターフェース --------------------------- */

/**
 * 音楽（ピアノ演奏）の入力源。現在の想定はマイクで演奏を聴き取り生データ化すること。
 * 将来 MIDI 等を足す場合もこの境界を実装する。
 */
interface MusicPerformanceInputSource {
    fun capture(durationSec: Int): PerformanceCapture

    /**
     * 演奏区間の開始/終了の合図。実マイク実装はこの間だけ録音し続け、
     * capture() は「直近 durationSec 秒ぶん」をリングバッファから切り出して返す。
     * モックは何もしなくてよい。
     */
    fun startListening() {}
    fun stopListening() {}
}

/** 生データ → 特徴量。 */
interface FeatureExtractor {
    fun extract(capture: PerformanceCapture, context: PracticeContext): PerformanceFeatures
}

/** 特徴量 → 評価（スコア＋故障点）。 */
interface Evaluator {
    fun evaluate(features: PerformanceFeatures, context: PracticeContext): Evaluation
}

/** 評価・文脈 → 先生の発話（自然言語）。 */
interface AiCoach {
    fun reply(style: TeacherStyle, input: CoachInput): CoachTurn
}

/**
 * [MusicPerformanceInputSource] → [FeatureExtractor] → [Evaluator] を束ねる。
 * gainen.png の「現状観測 → ギャップ分析」のアルゴリズム外殻に対応。
 * 各層は個別に実物へ差し替え可能。
 */
class DiagnosisEngine(
    private val inputSource: MusicPerformanceInputSource,
    private val extractor: FeatureExtractor,
    private val evaluator: Evaluator,
) {
    fun diagnose(durationSec: Int, context: PracticeContext): Evaluation {
        val capture = inputSource.capture(durationSec)
        val features = extractor.extract(capture, context)
        return evaluator.evaluate(features, context)
    }

    /** 演奏区間の開始合図（実マイク実装が録音を始める）。 */
    fun startListening() = inputSource.startListening()

    /** 演奏区間の終了合図。 */
    fun stopListening() = inputSource.stopListening()
}
