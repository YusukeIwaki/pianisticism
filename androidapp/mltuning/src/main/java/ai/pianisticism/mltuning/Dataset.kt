package ai.pianisticism.mltuning

import ai.pianisticism.analysis.AudioFeatureExtractor
import ai.pianisticism.analysis.EvaluatorModel
import ai.pianisticism.analysis.OnsetDetector
import ai.pianisticism.domain.ImprovementRequestType
import ai.pianisticism.synth.PerformanceProfile
import ai.pianisticism.synth.PianoSynth
import ai.pianisticism.synth.ScoreLibrary
import java.io.File
import kotlin.random.Random

/** 1 サンプル = 特徴量ベクトル + 注入した観点 degree（教師ラベル）。 */
data class Sample(
    val features: FloatArray,
    val labels: FloatArray,
)

/**
 * データセットの収集（合成）。
 * 楽譜バリエーション×テンポ×ランダムな観点プロファイルで演奏音声を合成し、
 * アプリと同一の解析パイプライン（OnsetDetector + AudioFeatureExtractor）で
 * 特徴量に落とす。注入した degree がそのまま教師ラベルになる。
 */
object DatasetBuilder {

    val LABEL_TYPES: List<ImprovementRequestType> = ImprovementRequestType.entries

    fun build(count: Int, seed: Long, onProgress: ((Int) -> Unit)? = null): List<Sample> {
        val rng = Random(seed)
        val extractor = AudioFeatureExtractor()
        val detector = OnsetDetector()
        val samples = mutableListOf<Sample>()
        var attempts = 0
        while (samples.size < count && attempts < count * 3) {
            attempts++
            val profile = randomProfile(rng)
            val score = ScoreLibrary.etude(
                variation = rng.nextInt(3),
                tempoBpm = 80f + rng.nextFloat() * 36f,
            )
            val clip = PianoSynth.renderPerformance(score, profile, seed = rng.nextLong())
            val analysis = detector.analyze(clip)
            if (analysis.events.size < AudioFeatureExtractor.MIN_EVENTS) continue
            val features = EvaluatorModel.featureVector(extractor.fromAnalysis(analysis))
            val labels = FloatArray(LABEL_TYPES.size) { i -> profile[LABEL_TYPES[i]] }
            samples += Sample(features, labels)
            onProgress?.invoke(samples.size)
        }
        return samples
    }

    /**
     * ランダムな観点プロファイル。
     * - 15% は完全にきれいな演奏（誤検知率の評価・学習のため）
     * - それ以外は 1〜3 観点をランダムに選び degree 0.3..1.0 を注入
     */
    fun randomProfile(rng: Random): PerformanceProfile {
        if (rng.nextFloat() < 0.15f) return PerformanceProfile.CLEAN
        val n = 1 + rng.nextInt(3)
        val types = LABEL_TYPES.shuffled(rng).take(n)
        return PerformanceProfile(types.associateWith { 0.3f + rng.nextFloat() * 0.7f })
    }

    fun writeCsv(samples: List<Sample>, file: File) {
        file.parentFile?.mkdirs()
        file.bufferedWriter().use { w ->
            w.appendLine(
                (EvaluatorModel.FEATURE_NAMES + LABEL_TYPES.map { "label_${it.name}" }).joinToString(","),
            )
            for (s in samples) {
                w.appendLine((s.features.asList() + s.labels.asList()).joinToString(","))
            }
        }
    }

    fun readCsv(file: File): List<Sample> {
        val lines = file.readLines()
        val featureCount = EvaluatorModel.FEATURE_NAMES.size
        return lines.drop(1).filter { it.isNotBlank() }.map { line ->
            val values = line.split(",").map { it.toFloat() }
            Sample(
                features = values.take(featureCount).toFloatArray(),
                labels = values.drop(featureCount).toFloatArray(),
            )
        }
    }
}
