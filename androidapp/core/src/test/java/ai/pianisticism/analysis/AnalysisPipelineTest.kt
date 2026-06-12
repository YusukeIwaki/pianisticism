package ai.pianisticism.analysis

import ai.pianisticism.domain.AudioClip
import ai.pianisticism.domain.ImprovementRequestType
import ai.pianisticism.synth.PerformanceProfile
import ai.pianisticism.synth.PianoSynth
import ai.pianisticism.synth.ScoreLibrary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** DSP プリミティブの正しさ。 */
class DspTest {

    @Test
    fun `FFT はサイン波のビンにピークを立てる`() {
        val n = 1024
        val sr = 16000
        val freq = 437.5f // ちょうど bin 28 = 437.5Hz
        val frame = FloatArray(n) { i -> sin(2.0 * PI * freq * i / sr).toFloat() }
        val mag = Dsp.magnitudeSpectrum(frame, Dsp.hannWindow(n))
        val peakBin = mag.indices.maxBy { mag[it] }
        assertEquals(28, peakBin)
    }

    @Test
    fun `YIN は 440Hz を 1 セント精度級で当てる`() {
        val sr = 16000
        val samples = FloatArray(sr) { i -> (0.5 * sin(2.0 * PI * 440.0 * i / sr)).toFloat() }
        val f0 = Yin.estimateF0(samples, offset = 100, windowSize = 1024, sampleRateHz = sr)
        assertTrue("estimated=$f0", abs(f0 - 440f) < 2f)
    }

    @Test
    fun `YIN は無音を unvoiced と判定する`() {
        val samples = FloatArray(8000)
        val f0 = Yin.estimateF0(samples, offset = 0, windowSize = 1024, sampleRateHz = 16000)
        assertEquals(Yin.UNVOICED, f0)
    }
}

/** オンセット検出: 合成演奏の発音数・ピッチを概ね言い当てられること。 */
class OnsetDetectorTest {

    @Test
    fun `合成エチュードの発音をおおむね検出する`() {
        val score = ScoreLibrary.etude(0)
        val clip = PianoSynth.renderPerformance(score, PerformanceProfile.CLEAN, seed = 1L)
        val events = OnsetDetector().detect(clip)
        // 楽譜は 40 音だが、両手の同時打鍵はモノラルでは 1 オンセットに融合する。
        // 異なる時刻の発音スロットは約 28。取りこぼしを許して 6 割以上を要求する。
        assertTrue("detected=${events.size}", events.size >= 17)
    }

    @Test
    fun `無音からはオンセットを検出しない`() {
        val clip = AudioClip(FloatArray(16000 * 3), 16000)
        assertTrue(OnsetDetector().detect(clip).isEmpty())
    }
}

/**
 * 特徴量の方向性: 観点 X を注入した演奏は、対応する特徴量が
 * きれいな演奏より悪化していること（学習の前提となる感度の検証）。
 */
class FeatureSensitivityTest {

    private val extractor = AudioFeatureExtractor()

    private fun features(profile: PerformanceProfile, seed: Long = 7L) =
        extractor.fromAnalysis(
            OnsetDetector().analyze(
                PianoSynth.renderPerformance(ScoreLibrary.etude(0), profile, seed)
            )
        )

    private fun profileOf(type: ImprovementRequestType, degree: Float) =
        PerformanceProfile(mapOf(type to degree))

    /** 複数 seed の平均で比較する（単一 seed の偶然を排除）。 */
    private fun avg(profile: PerformanceProfile, pick: (ai.pianisticism.domain.PerformanceFeatures) -> Float): Float =
        (0L until 6L).map { pick(features(profile, seed = 100 + it)) }.average().toFloat()

    @Test
    fun `休符後の出遅れを注入すると restRecoveryMs が悪化する`() {
        val clean = avg(PerformanceProfile.CLEAN) { it.restRecoveryMs }
        val faulty = avg(profileOf(ImprovementRequestType.LATE_AFTER_REST, 0.9f)) { it.restRecoveryMs }
        assertTrue("clean=$clean faulty=$faulty", faulty > clean + 15f)
    }

    @Test
    fun `ペダル濁りを注入すると pedalOverlapMs が悪化する`() {
        val clean = avg(PerformanceProfile.CLEAN) { it.pedalOverlapMs }
        val faulty = avg(profileOf(ImprovementRequestType.MUDDY_PEDAL, 0.9f)) { it.pedalOverlapMs }
        assertTrue("clean=$clean faulty=$faulty", faulty > clean + 20f)
    }

    @Test
    fun `旋律埋もれを注入すると lrBalanceDb が下がる`() {
        val clean = avg(PerformanceProfile.CLEAN) { it.lrBalanceDb }
        val faulty = avg(profileOf(ImprovementRequestType.MELODY_BURIED, 0.9f)) { it.lrBalanceDb }
        assertTrue("clean=$clean faulty=$faulty", faulty < clean - 3f)
    }

    @Test
    fun `平板化を注入すると dynamicRangeDb が縮む`() {
        val clean = avg(PerformanceProfile.CLEAN) { it.dynamicRangeDb }
        val faulty = avg(profileOf(ImprovementRequestType.FLAT_DYNAMICS, 0.9f)) { it.dynamicRangeDb }
        assertTrue("clean=$clean faulty=$faulty", faulty < clean - 2f)
    }

    @Test
    fun `機械的な演奏は phrasingNaturalness が下がる`() {
        val clean = avg(PerformanceProfile.CLEAN) { it.phrasingNaturalness }
        val faulty = avg(profileOf(ImprovementRequestType.UNNATURAL_PHRASING, 0.9f)) { it.phrasingNaturalness }
        assertTrue("clean=$clean faulty=$faulty", faulty < clean - 0.1f)
    }

    @Test
    fun `跳躍前の躊躇を注入すると leapHesitationMs が悪化する`() {
        val clean = avg(PerformanceProfile.CLEAN) { it.leapHesitationMs }
        val faulty = avg(profileOf(ImprovementRequestType.HESITATE_BEFORE_LEAP, 0.9f)) { it.leapHesitationMs }
        assertTrue("clean=$clean faulty=$faulty", faulty > clean + 25f)
    }

    @Test
    fun `連打の詰まりを注入すると ioiVarianceMs が悪化する`() {
        val clean = avg(PerformanceProfile.CLEAN) { it.ioiVarianceMs }
        val faulty = avg(profileOf(ImprovementRequestType.TENSE_REPEAT, 0.9f)) { it.ioiVarianceMs }
        assertTrue("clean=$clean faulty=$faulty", faulty > clean + 8f)
    }
}
