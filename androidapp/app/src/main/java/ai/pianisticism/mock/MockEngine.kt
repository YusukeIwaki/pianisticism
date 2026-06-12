package ai.pianisticism.mock

import ai.pianisticism.domain.Evaluation
import ai.pianisticism.domain.EvaluationComposer
import ai.pianisticism.domain.Evaluator
import ai.pianisticism.domain.ImprovementRequestType
import ai.pianisticism.domain.FeatureExtractor
import ai.pianisticism.domain.MusicPerformanceInputSource
import ai.pianisticism.domain.PerformanceCapture
import ai.pianisticism.domain.PerformanceFeatures
import ai.pianisticism.domain.Piece
import ai.pianisticism.domain.PracticeContext
import ai.pianisticism.domain.ProficiencySnapshot
import java.time.LocalDate
import kotlin.math.abs
import kotlin.random.Random

/** モックの音楽入力源。実際のマイク入力＋音響解析の代わりに合成キャプチャを返す。 */
class MockMusicPerformanceInputSource(private val rng: Random = Random.Default) : MusicPerformanceInputSource {
    override fun capture(durationSec: Int): PerformanceCapture =
        PerformanceCapture(
            durationSec = durationSec,
            noteCount = (durationSec * 4) + rng.nextInt(0, 8),
            seed = rng.nextLong(),
        )
}

/**
 * モックの特徴量抽出。熟練度と試行回数が高いほど誤差が小さくなるよう生成する。
 * capture.seed でシードするため、同じ入力なら再現する（テスト容易）。
 */
class MockFeatureExtractor : FeatureExtractor {
    override fun extract(capture: PerformanceCapture, context: PracticeContext): PerformanceFeatures {
        val rng = Random(capture.seed)
        val skill = (context.priorProficiency + context.attempt * 0.05f).coerceIn(0f, 0.95f)
        val noise = 1f - skill // 0(上手)..1(粗い)

        fun spread(maxExtra: Float, base: Float): Float =
            base + rng.nextFloat() * maxExtra * noise

        val ideal = PerformanceFeatures.IDEAL
        return PerformanceFeatures(
            onsetErrorMs = spread(110f, ideal.onsetErrorMs) * (if (rng.nextBoolean()) 1f else 0.6f),
            tempoDriftPct = spread(14f, ideal.tempoDriftPct),
            lrBalanceDb = ideal.lrBalanceDb - rng.nextFloat() * 10f * noise,
            restRecoveryMs = spread(220f, ideal.restRecoveryMs),
            pedalOverlapMs = spread(180f, ideal.pedalOverlapMs),
            ioiVarianceMs = spread(60f, ideal.ioiVarianceMs),
            velocityMean = ideal.velocityMean + rng.nextFloat() * 35f * noise,
            leapHesitationMs = spread(260f, ideal.leapHesitationMs),
            // 音楽性: 未熟なほど強弱が平板になり、フレーズが不自然になる。
            dynamicRangeDb = (ideal.dynamicRangeDb * (0.35f + 0.65f * skill) - rng.nextFloat() * 3f).coerceAtLeast(2f),
            phrasingNaturalness = (0.4f + 0.55f * skill - rng.nextFloat() * 0.15f * noise).coerceIn(0f, 1f),
        )
    }
}

/**
 * モックの評価。特徴量から各観点（崩れ・音楽性・工夫の余地）の程度をルールで算出する。
 * ゲーティング（曲のテクニカル要素との整合）・選抜・スコア化は学習済み評価器と
 * 共通の [EvaluationComposer]。
 */
class MockEvaluator : Evaluator {
    override fun evaluate(features: PerformanceFeatures, context: PracticeContext): Evaluation {
        fun deg(v: Float, lo: Float, hi: Float) = ((v - lo) / (hi - lo)).coerceIn(0f, 1f)

        val degrees = mapOf(
            // 崩れ（TECHNICAL）
            ImprovementRequestType.LATE_AFTER_REST to deg(features.restRecoveryMs, 60f, 240f),
            ImprovementRequestType.LEFT_HAND_RUSH to deg(abs(features.onsetErrorMs) + features.tempoDriftPct * 3f, 40f, 160f),
            ImprovementRequestType.TENSE_REPEAT to deg(features.ioiVarianceMs + (features.velocityMean - 80f).coerceAtLeast(0f), 25f, 90f),
            ImprovementRequestType.HESITATE_BEFORE_LEAP to deg(features.leapHesitationMs, 90f, 280f),
            ImprovementRequestType.MUDDY_PEDAL to deg(features.pedalOverlapMs, 60f, 200f),
            // 音楽性（MUSICALITY）
            ImprovementRequestType.MELODY_BURIED to deg(6f - features.lrBalanceDb, 2f, 12f),
            ImprovementRequestType.FLAT_DYNAMICS to deg(18f - features.dynamicRangeDb, 4f, 14f),
            ImprovementRequestType.UNNATURAL_PHRASING to deg(0.9f - features.phrasingNaturalness, 0.15f, 0.55f),
            // 工夫の余地（REFINEMENT）: 大きな崩れが無いときに浮かび上がる提案
            ImprovementRequestType.ROOM_FOR_EXPRESSION to deg(0.85f - features.phrasingNaturalness, 0.05f, 0.45f) * 0.7f,
        )
        return EvaluationComposer.compose(features, context, degrees)
    }
}

/**
 * モックの熟練度モデル。練習・レッスンの回数が増えるほど漸近的に上達する。
 * セクションごとのばらつきは曲IDとセクション番号で安定生成（「弱点」が一貫する）。
 */
object MockProgress {
    fun snapshot(
        piece: Piece,
        practiceCount: Int,
        lessonAchievedCount: Int,
        today: LocalDate,
    ): ProficiencySnapshot {
        val activity = practiceCount + lessonAchievedCount * 1.5f
        val overall = (activity / (activity + 5f)).coerceIn(0.05f, 0.98f)
        val perSection = piece.sections.associate { sec ->
            val stable = Random(piece.id.hashCode() * 31 + sec.index)
            val factor = 0.65f + stable.nextFloat() * 0.5f // 0.65..1.15
            sec.index to (overall * factor).coerceIn(0f, 1f)
        }
        return ProficiencySnapshot(
            overall = overall,
            perSection = perSection,
            tempoAchievedPct = (overall * 0.9f + 0.05f).coerceIn(0f, 1f),
            handsSeparateReady = overall >= 0.35f,
            throughPlayReady = overall >= 0.6f,
            takenOn = today,
        )
    }
}
