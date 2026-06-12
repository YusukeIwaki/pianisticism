package ai.pianisticism.synth

import ai.pianisticism.domain.ImprovementRequestType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * 「どの観点の問題を、どの程度（0..1）含む演奏か」。
 * データセット生成時はこれが教師ラベルの真値になる。
 */
data class PerformanceProfile(
    val degrees: Map<ImprovementRequestType, Float> = emptyMap(),
) {
    operator fun get(type: ImprovementRequestType): Float = degrees[type] ?: 0f

    companion object {
        val CLEAN = PerformanceProfile()
    }
}

/** 合成段階での 1 発音（演奏としての実時間・実レベル）。 */
data class PerfNote(
    val timeSec: Float,
    val midi: Int,
    val levelDb: Float,
    /** 減衰の伸び（1=普通。ペダル濁りで大きくなる）。 */
    val decayScale: Float,
    val hand: Hand,
)

/**
 * 楽譜 + 演奏プロファイル → 発音列。
 * きれいな演奏（人間らしい揺らぎ・フレーズの山・左手は控えめ）をベースに、
 * プロファイルの degree に比例した「崩れ・音楽性の問題」を物理的に注入する。
 * ImprovementRequestType の各観点と注入の対応は 1:1。
 */
class PerformanceRenderer(private val rng: Random) {

    fun perform(score: SynthScore, profile: PerformanceProfile): List<PerfNote> {
        val beatSec = 60f / score.tempoBpm
        val notes = score.notes
        val melodicArchAmp = 4f // フレーズの山の振幅 dB
        val phrasingLoss = profile[ImprovementRequestType.UNNATURAL_PHRASING]
        val expressionLoss = profile[ImprovementRequestType.ROOM_FOR_EXPRESSION]
        val flatDyn = profile[ImprovementRequestType.FLAT_DYNAMICS]

        // フレーズ表現の係数（機械的なほど 0 に近づく）
        val archScale = (1f - phrasingLoss) * (1f - 0.45f * expressionLoss) * (1f - flatDyn)
        val rubatoScale = (1f - phrasingLoss) * (1f - 0.5f * expressionLoss)
        val jitterMs = 8f * (1f - 0.7f * phrasingLoss)

        // 右手フレーズ位置（アーチ用）: 休符で区切る
        val rhNotes = notes.filter { it.hand == Hand.RIGHT }
        val phraseIndex = mutableMapOf<ScoreNote, Pair<Int, Int>>() // note -> (フレーズ内位置, フレーズ長)
        run {
            var phrase = mutableListOf<ScoreNote>()
            fun flush() {
                phrase.forEachIndexed { i, n -> phraseIndex[n] = i to phrase.size }
                phrase = mutableListOf()
            }
            for ((i, n) in rhNotes.withIndex()) {
                if (i > 0) {
                    val gap = n.startBeat - (rhNotes[i - 1].startBeat + rhNotes[i - 1].durBeats)
                    if (gap >= 1f) flush()
                }
                phrase.add(n)
            }
            flush()
        }

        // タイミングへの累積遅延（休符後の出遅れ・跳躍前の躊躇は以後の音も押す）
        var cumulativeDelaySec = 0f
        var prevRhMidi: Int? = null
        var prevEndBeat = 0f
        val rubatoPhase = rng.nextFloat() * 2f * PI.toFloat()

        val result = mutableListOf<PerfNote>()
        for (n in notes.sortedBy { it.startBeat }) {
            // --- ベースのタイミング: ルバート（緩やかな局所テンポの揺れ）＋微小ジッタ ---
            // 局所テンポ 1+0.04 sin(2πb/8) を拍 0..startBeat で積分した閉形式。
            // 絶対時刻を直接歪めると後半ほどズレが膨張するため、必ず積分で時刻化する。
            val warpedBeat = n.startBeat + 0.04f * rubatoScale * (8f / (2f * PI.toFloat())) *
                (kotlin.math.cos(rubatoPhase) - kotlin.math.cos(2f * PI.toFloat() * n.startBeat / 8f + rubatoPhase))
            var timeSec = warpedBeat * beatSec + cumulativeDelaySec
            timeSec += (rng.nextFloat() * 2f - 1f) * jitterMs / 1000f

            // --- 崩れの注入 ---
            if (n.hand == Hand.RIGHT) {
                val gapBeats = n.startBeat - prevEndBeat
                if (gapBeats >= 1f) {
                    val d = profile[ImprovementRequestType.LATE_AFTER_REST]
                    if (d > 0f) {
                        // 解析側の格子残差が折り返す（≈ tatum の 3/4）手前に収める
                        val late = d * (0.13f + 0.08f * rng.nextFloat())
                        timeSec += late
                        cumulativeDelaySec += late * 0.7f
                    }
                }
                val pm = prevRhMidi
                // 跳躍の躊躇はフレーズ中の跳躍のみ（休符明けは「出遅れ」と分離する）
                if (pm != null && abs(n.midi - pm) >= 7 && gapBeats < 1f) {
                    val d = profile[ImprovementRequestType.HESITATE_BEFORE_LEAP]
                    if (d > 0f) {
                        val wait = d * (0.09f + 0.09f * rng.nextFloat())
                        timeSec += wait
                        cumulativeDelaySec += wait * 0.7f
                    }
                }
                prevRhMidi = n.midi
                prevEndBeat = n.startBeat + n.durBeats
            } else {
                val d = profile[ImprovementRequestType.LEFT_HAND_RUSH]
                if (d > 0f) timeSec -= d * (0.030f + 0.045f * rng.nextFloat())
            }
            if (n.durBeats <= 0.5f) {
                val d = profile[ImprovementRequestType.TENSE_REPEAT]
                if (d > 0f) timeSec += (rng.nextFloat() * 2f - 1f) * d * 0.045f
            }

            // --- レベル: ベース −20dB、左手は −5dB、フレーズの山、ヒューマナイズ ---
            var levelDb = -20f + (rng.nextFloat() * 2f - 1f) * 1.5f
            if (n.hand == Hand.LEFT) levelDb -= 5f
            phraseIndex[n]?.let { (i, len) ->
                if (len > 1) {
                    val x = i.toFloat() / (len - 1)
                    levelDb += melodicArchAmp * archScale * (1f - (2f * x - 1f) * (2f * x - 1f))
                }
            }
            if (n.hand == Hand.RIGHT) {
                levelDb -= profile[ImprovementRequestType.MELODY_BURIED] * 9f
            }
            if (n.durBeats <= 0.5f) {
                levelDb += profile[ImprovementRequestType.TENSE_REPEAT] * 6f
            }
            // 平板化: 平均(-21dB 付近)へ圧縮
            if (flatDyn > 0f) levelDb = -21f + (levelDb + 21f) * (1f - 0.8f * flatDyn)

            // --- ペダル濁り: 減衰を伸ばして次の和声に重ねる ---
            val decayScale = 1f + profile[ImprovementRequestType.MUDDY_PEDAL] * 2.5f

            result += PerfNote(
                timeSec = timeSec.coerceAtLeast(0f),
                midi = n.midi,
                levelDb = levelDb,
                decayScale = decayScale,
                hand = n.hand,
            )
        }
        return result.sortedBy { it.timeSec }
    }
}
