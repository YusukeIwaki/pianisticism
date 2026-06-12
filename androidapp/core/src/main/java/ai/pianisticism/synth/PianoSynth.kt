package ai.pianisticism.synth

import ai.pianisticism.domain.AudioClip
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * 発音列 → ピアノ風のモノラル PCM。
 * 倍音の加算合成＋指数減衰＋短いアタックノイズ。リアルさよりも
 * 「オンセット・ピッチ・レベル・減衰がマイク解析で観測できる」ことを優先した音。
 */
object PianoSynth {

    const val SAMPLE_RATE = 16_000

    fun render(notes: List<PerfNote>, rng: Random, tailSec: Float = 0.8f): AudioClip {
        if (notes.isEmpty()) return AudioClip(FloatArray(SAMPLE_RATE), SAMPLE_RATE)
        val endSec = notes.maxOf { it.timeSec } + 3f + tailSec
        val out = FloatArray((endSec * SAMPLE_RATE).toInt())

        for (note in notes) {
            val f0 = 440.0 * 2.0.pow((note.midi - 69) / 12.0)
            val amp = 10.0.pow(note.levelDb / 20.0).toFloat()
            // 低音ほど長く鳴る。decayScale はペダル濁りの注入で伸びる。
            val tau = (0.5f * (220.0 / f0).pow(0.3).toFloat() * note.decayScale).coerceIn(0.15f, 2.5f)
            val durSec = min(tau * 4f, 3f)
            val durSamples = (durSec * SAMPLE_RATE).toInt()
            val start = (note.timeSec * SAMPLE_RATE).toInt()
            if (start >= out.size) continue

            val attackSamples = (0.004f * SAMPLE_RATE).toInt()
            val detune = 1.0 + (rng.nextDouble() - 0.5) * 0.001
            // 倍音（ナイキスト近くは捨てる）
            val partials = (1..6).filter { f0 * it * detune < SAMPLE_RATE * 0.45 }
            val phases = DoubleArray(partials.size) { rng.nextDouble() * 2.0 * PI }

            for (i in 0 until durSamples) {
                val idx = start + i
                if (idx >= out.size) break
                val t = i.toDouble() / SAMPLE_RATE
                val env = if (i < attackSamples) {
                    i.toFloat() / attackSamples
                } else {
                    exp(-((i - attackSamples).toFloat() / SAMPLE_RATE) / tau)
                }
                var v = 0.0
                for ((p, h) in partials.withIndex()) {
                    val hAmp = 1.0 / h.toDouble().pow(1.7)
                    v += hAmp * sin(2.0 * PI * f0 * h * detune * t + phases[p])
                }
                out[idx] += (amp * env * v * 0.5).toFloat()
                // 打鍵ノイズ（最初の 3ms）: オンセット検出が拾う広帯域成分
                if (i < (0.003f * SAMPLE_RATE).toInt()) {
                    out[idx] += amp * 0.25f * (rng.nextFloat() * 2f - 1f) * env
                }
            }
        }
        // 念のためソフトクリップ
        for (i in out.indices) {
            val v = out[i]
            if (v > 0.98f) out[i] = 0.98f else if (v < -0.98f) out[i] = -0.98f
        }
        return AudioClip(out, SAMPLE_RATE)
    }

    /** 楽譜＋プロファイルから一気に音を作る便利関数（データセット生成・テスト用）。 */
    fun renderPerformance(
        score: SynthScore,
        profile: PerformanceProfile,
        seed: Long,
    ): AudioClip {
        val rng = Random(seed)
        val notes = PerformanceRenderer(rng).perform(score, profile)
        return render(notes, rng)
    }
}
