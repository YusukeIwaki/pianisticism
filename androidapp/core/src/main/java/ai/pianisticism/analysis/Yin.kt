package ai.pianisticism.analysis

import kotlin.math.ln

/**
 * YIN（de Cheveigné & Kawahara, 2002）による単音ピッチ推定。
 * ピアノは和音も鳴るが、ここでは「支配的な基本周波数」を 1 つ取れれば十分
 * （跳躍検出・声部レジスタ判定に使うだけで、採譜はしない）。
 */
object Yin {

    const val UNVOICED = -1f

    /**
     * @return 推定基本周波数 Hz。確信が持てないときは [UNVOICED]。
     */
    fun estimateF0(
        samples: FloatArray,
        offset: Int,
        windowSize: Int,
        sampleRateHz: Int,
        minHz: Float = 55f,
        maxHz: Float = 1600f,
        threshold: Float = 0.18f,
    ): Float {
        val maxLag = (sampleRateHz / minHz).toInt().coerceAtMost(windowSize - 1)
        val minLag = (sampleRateHz / maxHz).toInt().coerceAtLeast(2)
        if (offset + windowSize + maxLag >= samples.size) return UNVOICED

        // 差分関数 d(tau)
        val d = FloatArray(maxLag + 1)
        for (tau in 1..maxLag) {
            var acc = 0.0
            for (i in 0 until windowSize) {
                val diff = samples[offset + i] - samples[offset + i + tau]
                acc += diff.toDouble() * diff
            }
            d[tau] = acc.toFloat()
        }
        // 累積平均正規化差分 d'(tau)
        val dn = FloatArray(maxLag + 1)
        dn[0] = 1f
        var running = 0f
        for (tau in 1..maxLag) {
            running += d[tau]
            dn[tau] = if (running > 0f) d[tau] * tau / running else 1f
        }
        // しきい値を最初に下回る谷を探す
        var tauEst = -1
        var tau = minLag
        while (tau <= maxLag) {
            if (dn[tau] < threshold) {
                while (tau + 1 <= maxLag && dn[tau + 1] < dn[tau]) tau++
                tauEst = tau
                break
            }
            tau++
        }
        if (tauEst < 0) return UNVOICED

        // 放物線補間でラグを精緻化
        val better = if (tauEst in 2 until maxLag) {
            val s0 = dn[tauEst - 1]
            val s1 = dn[tauEst]
            val s2 = dn[tauEst + 1]
            val denom = 2f * (2f * s1 - s2 - s0)
            if (denom != 0f) tauEst + (s2 - s0) / denom else tauEst.toFloat()
        } else {
            tauEst.toFloat()
        }
        return sampleRateHz / better
    }

    /** 周波数→MIDIノート番号（実数）。 */
    fun hzToMidi(hz: Float): Float =
        (69.0 + 12.0 * ln(hz / 440.0) / ln(2.0)).toFloat()
}
