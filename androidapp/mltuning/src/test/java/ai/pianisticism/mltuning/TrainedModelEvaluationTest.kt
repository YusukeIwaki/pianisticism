package ai.pianisticism.mltuning

import ai.pianisticism.analysis.AudioFeatureExtractor
import ai.pianisticism.analysis.EvaluatorModel
import ai.pianisticism.analysis.OnsetDetector
import ai.pianisticism.domain.ImprovementRequestType
import ai.pianisticism.synth.PerformanceProfile
import ai.pianisticism.synth.PianoSynth
import ai.pianisticism.synth.ScoreLibrary
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

/**
 * 同梱の学習済み Evaluator モデル（:core/resources/evaluator-model.txt）の単体評価。
 * 学習時と別 seed のホールドアウトデータを毎回合成して検証するので、
 * アプリを起動しなくても ./gradlew :mltuning:test だけでモデルの品質が判定できる。
 *
 * モデルを学習し直したら（:mltuning:trainModel）このテストを必ず通すこと。
 */
class TrainedModelEvaluationTest {

    companion object {
        private val model by lazy { EvaluatorModel.loadBundled() }

        /** 学習 seed（42 系）と重ならないホールドアウト。 */
        private lateinit var holdout: List<Sample>

        @BeforeClass
        @JvmStatic
        fun synthesizeHoldout() {
            holdout = DatasetBuilder.build(count = 120, seed = 990_001L)
        }
    }

    @Test
    fun `degree の平均絶対誤差が許容内`() {
        var absErr = 0.0
        var cnt = 0
        for (s in holdout) {
            val pred = Trainer.predictVector(model, s.features)
            for (k in pred.indices) {
                absErr += abs(pred[k] - s.labels[k]).toDouble()
                cnt++
            }
        }
        val mae = (absErr / cnt).toFloat()
        println("holdout degree MAE = $mae")
        assertTrue("MAE=$mae", mae < 0.18f)
    }

    @Test
    fun `観点ごとに予測と真値が正の相関を持つ`() {
        val weak = mutableListOf<String>()
        for ((k, type) in DatasetBuilder.LABEL_TYPES.withIndex()) {
            val labels = holdout.map { it.labels[k] }
            val preds = holdout.map { Trainer.predictVector(model, it.features)[k] }
            val r = pearson(labels, preds)
            println("corr[${type.name}] = $r")
            if (r < 0.35f) weak.add("${type.name}=$r")
        }
        // 全 9 観点中、相関が弱い観点は 2 つまで許す（モノラル音響からの分離が原理的に難しいものがある）
        assertTrue("weak correlations: $weak", weak.size <= 2)
    }

    @Test
    fun `単一の強い問題を注入したとき最上位の観点として言い当てる`() {
        val extractor = AudioFeatureExtractor()
        val detector = OnsetDetector()
        val rng = Random(770_001L)
        var hit = 0
        var topCategoryHit = 0
        var total = 0
        for (type in DatasetBuilder.LABEL_TYPES) {
            repeat(6) {
                val clip = PianoSynth.renderPerformance(
                    ScoreLibrary.etude(rng.nextInt(3), 80f + rng.nextFloat() * 36f),
                    PerformanceProfile(mapOf(type to 0.9f)),
                    seed = rng.nextLong(),
                )
                val analysis = detector.analyze(clip)
                if (analysis.events.size < AudioFeatureExtractor.MIN_EVENTS) return@repeat
                val pred = model.predict(extractor.fromAnalysis(analysis))
                val top = pred.entries.maxBy { it.value }.key
                total++
                if (top == type) hit++
                if (top.category == type.category) topCategoryHit++
            }
        }
        val acc = hit.toFloat() / total
        val catAcc = topCategoryHit.toFloat() / total
        println("top-1 accuracy = $acc ($hit/$total), category accuracy = $catAcc")
        assertTrue("top-1 acc=$acc", acc >= 0.5f)
        assertTrue("category acc=$catAcc", catAcc >= 0.6f)
    }

    @Test
    fun `きれいな演奏を問題だらけと誤認しない`() {
        val extractor = AudioFeatureExtractor()
        val detector = OnsetDetector()
        val rng = Random(880_001L)
        val cleanMax = mutableListOf<Float>()
        repeat(12) {
            val clip = PianoSynth.renderPerformance(
                ScoreLibrary.etude(rng.nextInt(3), 80f + rng.nextFloat() * 36f),
                PerformanceProfile.CLEAN,
                seed = rng.nextLong(),
            )
            val analysis = detector.analyze(clip)
            if (analysis.events.size < AudioFeatureExtractor.MIN_EVENTS) return@repeat
            cleanMax += model.predict(extractor.fromAnalysis(analysis)).values.max()
        }
        val meanMax = cleanMax.average().toFloat()
        println("clean mean(max degree) = $meanMax over ${cleanMax.size} runs")
        // きれいな演奏で「最も悪い観点」の平均 degree が 0.5 を超えるなら過剰検知
        assertTrue("meanMax=$meanMax", meanMax < 0.5f)
    }

    private fun pearson(a: List<Float>, b: List<Float>): Float {
        val ma = a.average()
        val mb = b.average()
        var num = 0.0; var da = 0.0; var db = 0.0
        for (i in a.indices) {
            val xa = a[i] - ma
            val xb = b[i] - mb
            num += xa * xb; da += xa * xa; db += xb * xb
        }
        if (da <= 1e-9 || db <= 1e-9) return 0f
        return (num / kotlin.math.sqrt(da * db)).toFloat()
    }
}
