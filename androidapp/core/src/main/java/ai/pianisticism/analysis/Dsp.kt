package ai.pianisticism.analysis

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/** 基本的な信号処理ユーティリティ（依存なし・JVM/Android 共用）。 */
object Dsp {

    /** in-place 反復 radix-2 FFT。サイズは 2 のべき乗であること。 */
    fun fft(re: FloatArray, im: FloatArray) {
        val n = re.size
        require(n == im.size && (n and (n - 1)) == 0) { "FFT size must be power of two" }
        // ビット反転並べ替え
        var j = 0
        for (i in 0 until n - 1) {
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
            var m = n shr 1
            while (m in 1..j) {
                j -= m
                m = m shr 1
            }
            j += m
        }
        // バタフライ
        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wRe = cos(ang).toFloat()
            val wIm = sin(ang).toFloat()
            var i = 0
            while (i < n) {
                var curRe = 1f
                var curIm = 0f
                for (k in 0 until len / 2) {
                    val aRe = re[i + k]
                    val aIm = im[i + k]
                    val bRe = re[i + k + len / 2] * curRe - im[i + k + len / 2] * curIm
                    val bIm = re[i + k + len / 2] * curIm + im[i + k + len / 2] * curRe
                    re[i + k] = aRe + bRe
                    im[i + k] = aIm + bIm
                    re[i + k + len / 2] = aRe - bRe
                    im[i + k + len / 2] = aIm - bIm
                    val nRe = curRe * wRe - curIm * wIm
                    curIm = curRe * wIm + curIm * wRe
                    curRe = nRe
                }
                i += len
            }
            len = len shl 1
        }
    }

    /** ハン窓。 */
    fun hannWindow(size: Int): FloatArray =
        FloatArray(size) { i -> (0.5 - 0.5 * cos(2.0 * PI * i / (size - 1))).toFloat() }

    /** 窓掛け済みフレームの振幅スペクトル（size/2+1 ビン）。 */
    fun magnitudeSpectrum(frame: FloatArray, window: FloatArray): FloatArray {
        val n = frame.size
        val re = FloatArray(n) { frame[it] * window[it] }
        val im = FloatArray(n)
        fft(re, im)
        return FloatArray(n / 2 + 1) { k -> sqrt(re[k] * re[k] + im[k] * im[k]) }
    }

    /** 区間 RMS。 */
    fun rms(samples: FloatArray, from: Int, to: Int): Float {
        val lo = from.coerceAtLeast(0)
        val hi = to.coerceAtMost(samples.size)
        if (hi <= lo) return 0f
        var acc = 0.0
        for (i in lo until hi) acc += samples[i].toDouble() * samples[i]
        return sqrt(acc / (hi - lo)).toFloat()
    }

    /** 振幅→dBFS（下限 -90dB）。 */
    fun toDb(amplitude: Float): Float = 20f * log10(max(amplitude, 3.16e-5f))

    /** 中央値。空なら fallback。 */
    fun median(values: List<Float>, fallback: Float = 0f): Float {
        if (values.isEmpty()) return fallback
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2f
    }

    /** p∈0..1 の分位点（線形補間なしの近傍値）。 */
    fun percentile(values: List<Float>, p: Float, fallback: Float = 0f): Float {
        if (values.isEmpty()) return fallback
        val sorted = values.sorted()
        val idx = ((sorted.size - 1) * p).toInt().coerceIn(0, sorted.size - 1)
        return sorted[idx]
    }

    /** 標準偏差。 */
    fun stddev(values: List<Float>): Float {
        if (values.size < 2) return 0f
        val mean = values.sum() / values.size
        var acc = 0.0
        for (v in values) acc += (v - mean).toDouble() * (v - mean)
        return sqrt(acc / (values.size - 1)).toFloat()
    }
}
