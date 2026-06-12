package ai.pianisticism.analysis

import ai.pianisticism.domain.AudioClip
import kotlin.math.max

/** 検出した 1 発音。 */
data class NoteEvent(
    val timeSec: Float,
    /** 打鍵直後のピーク RMS（dBFS）。タッチの強さの代理。 */
    val levelDb: Float,
    /** 推定 MIDI ノート（実数）。取れなかったら NaN。 */
    val midi: Float,
    /** 低域（左手レジスタ）由来のオンセットらしいか。 */
    val isBass: Boolean,
    /** このオンセットから次のオンセットまでの「音の切れ」。1.0 = まったく減衰せず重なる。 */
    val sustainIntoNext: Float,
)

/** クリップ全体の解析結果。発音列に加え、声部バランスの material になる帯域エネルギーを持つ。 */
data class PerformanceAnalysis(
    val events: List<NoteEvent>,
    /** 高域（旋律レジスタ）− 低域（伴奏レジスタ）の総エネルギー差 dB。旋律が埋もれると下がる。 */
    val bandBalanceDb: Float,
)

/**
 * スペクトラルフラックスによるオンセット検出＋発音ごとのピッチ/レベル推定。
 * マイク 1 本のモノラル PCM から、特徴量計算に必要な発音列 [NoteEvent] を起こす。
 */
class OnsetDetector(
    private val frameSize: Int = 1024,
    private val hopSize: Int = 256,
) {
    /** 低域/高域の境界（Hz）。およそ E4 付近。左手伴奏 vs 右手旋律の粗い代理。 */
    private val bassSplitHz = 330f

    fun detect(clip: AudioClip): List<NoteEvent> = analyze(clip).events

    fun analyze(clip: AudioClip): PerformanceAnalysis {
        val samples = clip.samples
        val sr = clip.sampleRateHz
        if (samples.size < frameSize * 4) return PerformanceAnalysis(emptyList(), 0f)

        val window = Dsp.hannWindow(frameSize)
        val frameCount = (samples.size - frameSize) / hopSize
        if (frameCount < 8) return PerformanceAnalysis(emptyList(), 0f)

        val splitBin = (bassSplitHz * frameSize / sr).toInt().coerceAtLeast(1)
        val flux = FloatArray(frameCount)
        val fluxLow = FloatArray(frameCount)
        var energyLow = 0.0
        var energyHigh = 0.0
        var prev: FloatArray? = null
        val frame = FloatArray(frameSize)
        for (t in 0 until frameCount) {
            System.arraycopy(samples, t * hopSize, frame, 0, frameSize)
            val mag = Dsp.magnitudeSpectrum(frame, window)
            for (k in mag.indices) {
                val e = mag[k].toDouble() * mag[k]
                if (k <= splitBin) energyLow += e else energyHigh += e
            }
            val p = prev
            if (p != null) {
                var total = 0f
                var low = 0f
                for (k in mag.indices) {
                    val d = mag[k] - p[k]
                    if (d > 0f) {
                        total += d
                        if (k <= splitBin) low += d
                    }
                }
                flux[t] = total
                fluxLow[t] = low
            }
            prev = mag
        }
        val bandBalanceDb =
            (10.0 * kotlin.math.log10((energyHigh + 1e-9) / (energyLow + 1e-9))).toFloat()

        val peaks = pickPeaks(flux, sr).filter { t ->
            // 本物の発音は直後にエネルギーのピークが立つ。減衰中の揺らぎ（余韻の唸り）を除外する。
            val at = t * hopSize
            val before = Dsp.rms(samples, at - (0.06f * sr).toInt(), at - (0.01f * sr).toInt())
            var afterPeak = 0f
            var s = at
            val end = (at + (0.06f * sr).toInt()).coerceAtMost(samples.size)
            while (s + 256 <= end) {
                afterPeak = max(afterPeak, Dsp.rms(samples, s, s + 256))
                s += 128
            }
            afterPeak > before * 1.12f && Dsp.toDb(afterPeak) > -45f
        }
        val events = peaks.map { t ->
            val onsetSample = t * hopSize
            val timeSec = onsetSample.toFloat() / sr
            // 打鍵直後 80ms のピーク RMS をレベルとする
            var peakRms = 0f
            var s = onsetSample
            val end = (onsetSample + (0.08f * sr).toInt()).coerceAtMost(samples.size)
            while (s + 256 <= end) {
                peakRms = max(peakRms, Dsp.rms(samples, s, s + 256))
                s += 128
            }
            val lowRatio = if (flux[t] > 0f) fluxLow[t] / flux[t] else 0f
            val f0 = Yin.estimateF0(
                samples = samples,
                offset = (onsetSample + (0.015f * sr).toInt()).coerceAtMost(samples.size - 1),
                windowSize = frameSize,
                sampleRateHz = sr,
            )
            NoteEvent(
                timeSec = timeSec,
                levelDb = Dsp.toDb(peakRms),
                midi = if (f0 > 0f) Yin.hzToMidi(f0) else Float.NaN,
                // 低音は倍音の多くが高域に乗るため、しきい値は 0.5 より低め
                isBass = lowRatio > 0.35f,
                sustainIntoNext = 0f, // 後段で埋める
            )
        }.let { fillSustain(it, samples, sr) }
        return PerformanceAnalysis(events, bandBalanceDb)
    }

    /** 適応しきい値＋極大でピークを選ぶ。最小間隔 ~60ms。 */
    private fun pickPeaks(flux: FloatArray, sr: Int): List<Int> {
        val n = flux.size
        val minGapFrames = (0.06f * sr / hopSize).toInt().coerceAtLeast(1)
        val globalMean = flux.average().toFloat()
        val result = mutableListOf<Int>()
        var lastPeak = -minGapFrames
        for (t in 2 until n - 2) {
            val v = flux[t]
            if (v <= flux[t - 1] || v < flux[t + 1]) continue
            // 周辺 ±10 フレームの平均に対する相対しきい値
            var local = 0f
            var cnt = 0
            for (u in (t - 10).coerceAtLeast(0)..(t + 10).coerceAtMost(n - 1)) {
                local += flux[u]; cnt++
            }
            local /= cnt
            if (v < local * 1.4f + globalMean * 0.12f) continue
            if (t - lastPeak < minGapFrames) continue
            result.add(t)
            lastPeak = t
        }
        return result
    }

    /**
     * 隣接発音間の「音の切れ」: 次のオンセット直前の最小 RMS / この発音のピーク RMS。
     * ペダルで濁っていると 1 に近づき、きちんと切れていると 0 に近づく。
     */
    private fun fillSustain(events: List<NoteEvent>, samples: FloatArray, sr: Int): List<NoteEvent> {
        if (events.size < 2) return events
        return events.mapIndexed { i, e ->
            if (i == events.size - 1) return@mapIndexed e
            val startSample = (e.timeSec * sr).toInt()
            val nextSample = (events[i + 1].timeSec * sr).toInt()
            if (nextSample - startSample < 512) return@mapIndexed e
            val peak = Dsp.rms(samples, startSample, startSample + 1024)
            // 次のオンセット直前 40ms の RMS（攻撃成分が混じらないよう少し手前）
            val tailEnd = (nextSample - (0.01f * sr).toInt()).coerceAtLeast(startSample + 512)
            val tailStart = (tailEnd - (0.04f * sr).toInt()).coerceAtLeast(startSample)
            val valley = Dsp.rms(samples, tailStart, tailEnd)
            val ratio = if (peak > 1e-6f) (valley / peak).coerceIn(0f, 1f) else 0f
            e.copy(sustainIntoNext = ratio)
        }
    }
}
