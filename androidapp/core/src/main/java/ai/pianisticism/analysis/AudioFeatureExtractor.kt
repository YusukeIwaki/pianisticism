package ai.pianisticism.analysis

import ai.pianisticism.domain.FeatureExtractor
import ai.pianisticism.domain.PerformanceCapture
import ai.pianisticism.domain.PerformanceFeatures
import ai.pianisticism.domain.PracticeContext
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor

/**
 * 実音響の特徴量抽出。マイク PCM（[PerformanceCapture.audio]）から
 * オンセット列を起こし、拍構造への当てはめで [PerformanceFeatures] を計算する。
 *
 * audio が無い capture（モック入力源）や発音が少なすぎる場合は [fallback]
 * （通常は MockFeatureExtractor）へ委譲する。学習データ生成（:mltuning）でも
 * 全く同じこのクラスを使うため、学習時と推論時で特徴量の定義が一致する。
 */
class AudioFeatureExtractor(
    private val fallback: FeatureExtractor? = null,
    private val onsetDetector: OnsetDetector = OnsetDetector(),
) : FeatureExtractor {

    override fun extract(capture: PerformanceCapture, context: PracticeContext): PerformanceFeatures {
        val clip = capture.audio
        val analysis = if (clip != null) onsetDetector.analyze(clip) else null
        if (analysis == null || analysis.events.size < MIN_EVENTS) {
            fallback?.let { return it.extract(capture, context) }
        }
        return fromAnalysis(analysis ?: PerformanceAnalysis(emptyList(), 6f))
    }

    /** 解析結果から特徴量を計算する（解析の本体。テスト・学習から直接呼べる）。 */
    fun fromAnalysis(analysis: PerformanceAnalysis): PerformanceFeatures {
        val events = analysis.events
        if (events.size < MIN_EVENTS) return PerformanceFeatures.IDEAL

        val times = events.map { it.timeSec }
        val iois = times.zipWithNext { a, b -> (b - a) * 1000f } // ms

        // ---- tatum（最小拍単位）の推定: 速い側の IOI クラスタの中央値 → 残差最小化で精密化 ----
        // 長い休符の「出遅れ」は格子の整数倍との残差で測るため、数 % の tatum 誤差が
        // 数拍分に増幅される。粗い推定のあと ±20% を走査して残差 L1 が最小の値に合わせ込む。
        val playable = iois.filter { it in 90f..1500f }
        val quarterLow = Dsp.percentile(playable, 0.25f, fallback = 300f)
        val tatumCoarse = Dsp.median(playable.filter { it in quarterLow * 0.6f..quarterLow * 1.6f }, fallback = quarterLow)
            .coerceIn(90f, 1500f)
        val tatumMs = refineTatum(playable, tatumCoarse)

        // ---- 声部ストリーム: ピッチで旋律（高音域）と伴奏（低音域）に粗く分ける ----
        val treble = events.filter { e -> if (!e.midi.isNaN()) e.midi >= 58f else !e.isBass }
        val melodyStream = if (treble.size >= 4) treble else events

        // ---- 全体のタイミング精度: tatum 格子への残差 ----
        val devs = iois.map { centeredResidualMs(it, tatumMs) }
        val onsetErrorMs = if (devs.isNotEmpty()) devs.map { abs(it) }.average().toFloat() else 10f

        // 音価の混在（四分と八分）に影響されないよう、IOI ごとの「含意 tatum」
        // = ioi / round(ioi/tatum) でセグメントごとの局所テンポを出す。
        val segTempos = times.chunked((times.size / 4).coerceAtLeast(4)).mapNotNull { seg ->
            val implied = seg.zipWithNext { a, b -> (b - a) * 1000f }
                .filter { it in 90f..1500f }
                .mapNotNull { ioi ->
                    val k = kotlin.math.round(ioi / tatumMs)
                    if (k >= 1f) ioi / k else null
                }
            if (implied.size >= 2) Dsp.median(implied) else null
        }
        val tempoDriftPct = if (segTempos.size >= 2) {
            val mean = segTempos.average().toFloat()
            if (mean > 0f) (segTempos.max() - segTempos.min()) / mean * 100f else 0f
        } else 0f

        // ---- 休符後の再開遅延: 旋律ストリームの長い空白のあとの入りの残差 ----
        val melodyTimes = melodyStream.map { it.timeSec }
        val melodyIois = melodyTimes.zipWithNext { a, b -> (b - a) * 1000f }
        val melodyBeatMs = Dsp.median(melodyIois.filter { it in 90f..1500f }, fallback = tatumMs * 2f)
        val restGapMs = melodyBeatMs * 1.8f
        val restLateness = melodyIois.filter { it >= restGapMs }
            .map { centeredResidualMs(it, tatumMs).coerceAtLeast(0f) }
        val restRecoveryMs = if (restLateness.isNotEmpty()) 30f + restLateness.average().toFloat() else 30f

        // ---- 跳躍前の躊躇: 旋律ストリームで音程が大きく飛ぶ直前の余分な間 ----
        // ピッチの取れなかった発音は飛ばし、ピッチ列としての隣接で跳躍を見る。
        val pitched = melodyStream.filter { !it.midi.isNaN() }
        val leapExtras = mutableListOf<Float>()
        for (i in 1 until pitched.size) {
            val gap = (pitched[i].timeSec - pitched[i - 1].timeSec) * 1000f
            if (abs(pitched[i].midi - pitched[i - 1].midi) >= 7f && gap < restGapMs) {
                leapExtras.add(centeredResidualMs(gap, tatumMs).coerceAtLeast(0f))
            }
        }
        val leapHesitationMs = if (leapExtras.isNotEmpty()) 40f + leapExtras.average().toFloat() else 40f

        // ---- 連打・走句の粒立ち: 速い IOI の格子残差のばらつき ----
        val fastResiduals = iois.filter { it in 90f..tatumMs * 1.4f }
            .map { centeredResidualMs(it, tatumMs) }
        val ioiVarianceMs = when {
            fastResiduals.size >= 3 -> Dsp.stddev(fastResiduals)
            playable.isNotEmpty() -> Dsp.stddev(playable.map { centeredResidualMs(it, tatumMs) }) * 0.7f
            else -> 12f
        }

        // ---- ペダル濁り: 発音間で音が切れずに重なっている度合い ----
        val sustains = events.dropLast(1).map { it.sustainIntoNext }
        val pedalOverlapMs = if (sustains.isNotEmpty()) (sustains.average().toFloat() * 280f) else 20f

        // ---- 音楽性 ----
        // 声部バランス: 帯域エネルギー比（オンセット単位の分類より頑健）
        val lrBalanceDb = analysis.bandBalanceDb

        val levels = events.map { it.levelDb }
        val meanDb = levels.average().toFloat()
        val velocityMean = ((meanDb + 60f) * 2.4f).coerceIn(1f, 127f)
        val dynamicRangeDb = Dsp.percentile(levels, 0.9f) - Dsp.percentile(levels, 0.1f)

        val phrasingNaturalness = phrasingScore(melodyStream, iois, tatumMs)

        return PerformanceFeatures(
            onsetErrorMs = onsetErrorMs,
            tempoDriftPct = tempoDriftPct,
            lrBalanceDb = lrBalanceDb,
            restRecoveryMs = restRecoveryMs,
            pedalOverlapMs = pedalOverlapMs,
            ioiVarianceMs = ioiVarianceMs,
            velocityMean = velocityMean,
            leapHesitationMs = leapHesitationMs,
            dynamicRangeDb = dynamicRangeDb,
            phrasingNaturalness = phrasingNaturalness,
        )
    }

    /** 粗い tatum の ±20% を走査し、IOI 群の格子残差 L1 が最小の tatum に合わせ込む。 */
    private fun refineTatum(ioisMs: List<Float>, coarse: Float): Float {
        if (ioisMs.size < 4) return coarse
        var best = coarse
        var bestCost = Float.MAX_VALUE
        var c = coarse * 0.8f
        while (c <= coarse * 1.2f) {
            var cost = 0f
            for (ioi in ioisMs) cost += abs(centeredResidualMs(ioi, c))
            if (cost < bestCost) {
                bestCost = cost
                best = c
            }
            c += 1f
        }
        return best
    }

    /**
     * IOI を tatum 格子に当てはめた残差（ms）。+ は「本来より長い間」。
     * 格子の 3/4 を超える残差は次の格子に近いとみなして負側へ折り返す。
     */
    private fun centeredResidualMs(gapMs: Float, tatumMs: Float): Float {
        if (tatumMs <= 0f) return 0f
        val r = gapMs - floor(gapMs / tatumMs) * tatumMs
        return if (r < 0.75f * tatumMs) r else r - tatumMs
    }

    /**
     * フレーズの自然さ 0..1。
     * (a) 旋律フレーズ内の強弱が「山なり」を描いているか（アーチ相関）
     * (b) テンポの揺れが「人間らしい適度な量」か（揺れゼロ=機械的、過大=乱れ）
     */
    private fun phrasingScore(melody: List<NoteEvent>, allIoisMs: List<Float>, tatumMs: Float): Float {
        if (melody.size < 4) return 0.5f
        // (a) アーチ: 休符区切り（なければ 8 音窓）ごとにレベル列と山型テンプレートの相関
        val phrases = mutableListOf<List<NoteEvent>>()
        var cur = mutableListOf(melody.first())
        for (i in 1 until melody.size) {
            val gap = (melody[i].timeSec - melody[i - 1].timeSec) * 1000f
            if (gap >= tatumMs * 3.5f && cur.size >= 4) {
                phrases.add(cur)
                cur = mutableListOf()
            }
            cur.add(melody[i])
        }
        if (cur.size >= 4) phrases.add(cur)
        val phraseList = if (phrases.isEmpty()) melody.chunked(8).filter { it.size >= 4 } else phrases

        val archCorrs = phraseList.map { phrase ->
            val levels = phrase.map { it.levelDb }
            val arch = phrase.indices.map { i ->
                val x = i.toFloat() / (phrase.size - 1).coerceAtLeast(1)
                1f - (2f * x - 1f) * (2f * x - 1f)
            }
            correlation(levels, arch)
        }
        val archScore = if (archCorrs.isEmpty()) 0.5f
        else archCorrs.map { ((it + 0.2f) / 0.9f).coerceIn(0f, 1f) }.average().toFloat()

        // (b) ルバート: 拍内 IOI の変動係数 cv。4〜5% 付近が最も自然。
        val beatIois = allIoisMs.filter { it in tatumMs * 0.6f..tatumMs * 1.6f }
        val rubatoScore = if (beatIois.size >= 4) {
            val cv = Dsp.stddev(beatIois) / beatIois.average().toFloat()
            exp(-((cv - 0.045f) * (cv - 0.045f)) / (2f * 0.035f * 0.035f))
        } else 0.5f

        return (0.55f * archScore + 0.45f * rubatoScore).coerceIn(0f, 1f)
    }

    private fun correlation(a: List<Float>, b: List<Float>): Float {
        val n = a.size
        if (n < 3 || n != b.size) return 0f
        val ma = a.average().toFloat()
        val mb = b.average().toFloat()
        var num = 0f; var da = 0f; var db = 0f
        for (i in 0 until n) {
            val xa = a[i] - ma
            val xb = b[i] - mb
            num += xa * xb; da += xa * xa; db += xb * xb
        }
        if (da <= 1e-6f || db <= 1e-6f) return 0f
        return num / kotlin.math.sqrt(da * db)
    }

    companion object {
        /** これ未満の発音数では拍解析が成立しない。 */
        const val MIN_EVENTS = 8
    }
}
