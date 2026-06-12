package ai.pianisticism.analysis

import ai.pianisticism.domain.ImprovementRequestType
import ai.pianisticism.domain.PerformanceFeatures
import java.io.BufferedReader
import java.io.InputStream
import java.io.Writer
import kotlin.math.exp
import kotlin.math.tanh

/**
 * 特徴量(10) → 観点ごとの degree(9) を返す小さな MLP（隠れ層 1・tanh、出力 sigmoid）。
 * :mltuning の学習器が書き出すテキスト形式（依存ライブラリ不要）を読み書きする。
 *
 * 形式（# 行はコメント）:
 *   featureNames <スペース区切り>
 *   outputTypes <ImprovementRequestType 名のスペース区切り>
 *   featureMean <float...>
 *   featureStd <float...>
 *   w1 <行数 列数> 続けて各行
 *   b1 <float...>
 *   w2 <行数 列数> 続けて各行
 *   b2 <float...>
 */
class EvaluatorModel(
    val outputTypes: List<ImprovementRequestType>,
    private val featureMean: FloatArray,
    private val featureStd: FloatArray,
    private val w1: Array<FloatArray>, // [hidden][in]
    private val b1: FloatArray,
    private val w2: Array<FloatArray>, // [out][hidden]
    private val b2: FloatArray,
) {

    fun predict(features: PerformanceFeatures): Map<ImprovementRequestType, Float> {
        val x = featureVector(features)
        val xs = FloatArray(x.size) { i ->
            val sd = if (featureStd[i] > 1e-6f) featureStd[i] else 1f
            (x[i] - featureMean[i]) / sd
        }
        val h = FloatArray(b1.size) { j ->
            var acc = b1[j]
            for (i in xs.indices) acc += w1[j][i] * xs[i]
            tanh(acc)
        }
        val out = FloatArray(b2.size) { k ->
            var acc = b2[k]
            for (j in h.indices) acc += w2[k][j] * h[j]
            sigmoid(acc)
        }
        return outputTypes.indices.associate { k -> outputTypes[k] to out[k] }
    }

    fun save(writer: Writer) {
        fun floats(v: FloatArray) = v.joinToString(" ")
        writer.appendLine("# Pianisticism evaluator model (features -> improvement-request degrees)")
        writer.appendLine("featureNames ${FEATURE_NAMES.joinToString(" ")}")
        writer.appendLine("outputTypes ${outputTypes.joinToString(" ") { it.name }}")
        writer.appendLine("featureMean ${floats(featureMean)}")
        writer.appendLine("featureStd ${floats(featureStd)}")
        writer.appendLine("w1 ${w1.size} ${w1[0].size}")
        w1.forEach { writer.appendLine(floats(it)) }
        writer.appendLine("b1 ${floats(b1)}")
        writer.appendLine("w2 ${w2.size} ${w2[0].size}")
        w2.forEach { writer.appendLine(floats(it)) }
        writer.appendLine("b2 ${floats(b2)}")
    }

    companion object {
        /** モデル入力の順序定義。学習と推論で必ずこれを使う。 */
        val FEATURE_NAMES = listOf(
            "onsetErrorMs", "tempoDriftPct", "lrBalanceDb", "restRecoveryMs", "pedalOverlapMs",
            "ioiVarianceMs", "velocityMean", "leapHesitationMs", "dynamicRangeDb", "phrasingNaturalness",
        )

        fun featureVector(f: PerformanceFeatures): FloatArray = floatArrayOf(
            f.onsetErrorMs, f.tempoDriftPct, f.lrBalanceDb, f.restRecoveryMs, f.pedalOverlapMs,
            f.ioiVarianceMs, f.velocityMean, f.leapHesitationMs, f.dynamicRangeDb, f.phrasingNaturalness,
        )

        fun sigmoid(x: Float): Float = 1f / (1f + exp(-x))

        /** クラスパスリソース（:core 同梱の学習済みモデル）から読む。 */
        fun loadBundled(): EvaluatorModel {
            val stream = EvaluatorModel::class.java.getResourceAsStream(BUNDLED_RESOURCE)
                ?: error("bundled evaluator model not found: $BUNDLED_RESOURCE")
            return load(stream)
        }

        const val BUNDLED_RESOURCE = "/ai/pianisticism/analysis/evaluator-model.txt"

        fun load(stream: InputStream): EvaluatorModel {
            val lines = stream.bufferedReader().use(BufferedReader::readLines)
                .filter { it.isNotBlank() && !it.startsWith("#") }
            var idx = 0
            fun next(): String = lines[idx++]
            fun expect(key: String): List<String> {
                val parts = next().split(" ").filter { it.isNotBlank() }
                require(parts.first() == key) { "expected '$key' but got '${parts.first()}'" }
                return parts.drop(1)
            }

            expect("featureNames") // 検証目的のみ（順序は FEATURE_NAMES 固定）
            val outputTypes = expect("outputTypes").map { ImprovementRequestType.valueOf(it) }
            val mean = expect("featureMean").map { it.toFloat() }.toFloatArray()
            val std = expect("featureStd").map { it.toFloat() }.toFloatArray()

            fun matrix(key: String): Array<FloatArray> {
                val dims = expect(key)
                val rows = dims[0].toInt()
                return Array(rows) {
                    next().split(" ").filter { s -> s.isNotBlank() }.map { s -> s.toFloat() }.toFloatArray()
                }
            }
            val w1 = matrix("w1")
            val b1 = expect("b1").map { it.toFloat() }.toFloatArray()
            val w2 = matrix("w2")
            val b2 = expect("b2").map { it.toFloat() }.toFloatArray()
            return EvaluatorModel(outputTypes, mean, std, w1, b1, w2, b2)
        }
    }
}
