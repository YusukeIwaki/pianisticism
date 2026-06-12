package ai.pianisticism.mltuning

import ai.pianisticism.analysis.EvaluatorModel
import kotlin.math.exp
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random

/**
 * 特徴量(10) → 観点 degree(9) の MLP 回帰の学習器。
 * 依存ライブラリなしの素朴な実装（隠れ層 1・tanh・出力 sigmoid・MSE・モメンタム SGD）。
 * データ量・次元が小さいのでフルバッチで十分速い。
 */
class Trainer(
    private val hiddenSize: Int = 20,
    private val epochs: Int = 4000,
    private val learningRate: Float = 0.05f,
    private val momentum: Float = 0.9f,
    private val seed: Long = 42L,
) {

    data class Result(
        val model: EvaluatorModel,
        val trainMse: Float,
        val validationMse: Float,
    )

    fun train(samples: List<Sample>, validationRatio: Float = 0.15f): Result {
        require(samples.size >= 20) { "not enough samples: ${samples.size}" }
        val rng = Random(seed)
        val shuffled = samples.shuffled(rng)
        val valCount = (samples.size * validationRatio).toInt().coerceAtLeast(1)
        val valSet = shuffled.take(valCount)
        val trainSet = shuffled.drop(valCount)

        val inDim = trainSet[0].features.size
        val outDim = trainSet[0].labels.size

        // 入力の標準化パラメータ（モデルに同梱して推論時も適用）
        val mean = FloatArray(inDim)
        val std = FloatArray(inDim)
        for (i in 0 until inDim) {
            val vs = trainSet.map { it.features[i] }
            mean[i] = vs.average().toFloat()
            std[i] = sqrt(vs.sumOf { v -> (v - mean[i]).toDouble() * (v - mean[i]) } / vs.size)
                .toFloat().coerceAtLeast(1e-4f)
        }
        fun standardize(x: FloatArray) = FloatArray(inDim) { i -> (x[i] - mean[i]) / std[i] }
        val xs = trainSet.map { standardize(it.features) }
        val ys = trainSet.map { it.labels }

        // Xavier 初期化
        fun init(rows: Int, cols: Int): Array<FloatArray> {
            val scale = sqrt(6f / (rows + cols))
            return Array(rows) { FloatArray(cols) { (rng.nextFloat() * 2f - 1f) * scale } }
        }
        val w1 = init(hiddenSize, inDim)
        val b1 = FloatArray(hiddenSize)
        val w2 = init(outDim, hiddenSize)
        val b2 = FloatArray(outDim)
        val vw1 = Array(hiddenSize) { FloatArray(inDim) }
        val vb1 = FloatArray(hiddenSize)
        val vw2 = Array(outDim) { FloatArray(hiddenSize) }
        val vb2 = FloatArray(outDim)

        val n = xs.size
        repeat(epochs) {
            // 勾配（フルバッチ）
            val gw1 = Array(hiddenSize) { FloatArray(inDim) }
            val gb1 = FloatArray(hiddenSize)
            val gw2 = Array(outDim) { FloatArray(hiddenSize) }
            val gb2 = FloatArray(outDim)

            for (s in 0 until n) {
                val x = xs[s]
                val y = ys[s]
                // forward
                val h = FloatArray(hiddenSize) { j ->
                    var a = b1[j]
                    for (i in 0 until inDim) a += w1[j][i] * x[i]
                    tanh(a)
                }
                val o = FloatArray(outDim) { k ->
                    var a = b2[k]
                    for (j in 0 until hiddenSize) a += w2[k][j] * h[j]
                    1f / (1f + exp(-a))
                }
                // backward (MSE + sigmoid + tanh)
                val dOut = FloatArray(outDim) { k -> 2f * (o[k] - y[k]) * o[k] * (1f - o[k]) / outDim }
                val dHidden = FloatArray(hiddenSize)
                for (k in 0 until outDim) {
                    gb2[k] += dOut[k]
                    for (j in 0 until hiddenSize) {
                        gw2[k][j] += dOut[k] * h[j]
                        dHidden[j] += dOut[k] * w2[k][j]
                    }
                }
                for (j in 0 until hiddenSize) {
                    val d = dHidden[j] * (1f - h[j] * h[j])
                    gb1[j] += d
                    for (i in 0 until inDim) gw1[j][i] += d * x[i]
                }
            }
            // モメンタム SGD 更新
            val lr = learningRate / n
            for (j in 0 until hiddenSize) {
                vb1[j] = momentum * vb1[j] - lr * gb1[j]; b1[j] += vb1[j]
                for (i in 0 until inDim) {
                    vw1[j][i] = momentum * vw1[j][i] - lr * gw1[j][i]; w1[j][i] += vw1[j][i]
                }
            }
            for (k in 0 until outDim) {
                vb2[k] = momentum * vb2[k] - lr * gb2[k]; b2[k] += vb2[k]
                for (j in 0 until hiddenSize) {
                    vw2[k][j] = momentum * vw2[k][j] - lr * gw2[k][j]; w2[k][j] += vw2[k][j]
                }
            }
        }

        val model = EvaluatorModel(DatasetBuilder.LABEL_TYPES, mean, std, w1, b1, w2, b2)
        return Result(
            model = model,
            trainMse = mse(model, trainSet),
            validationMse = mse(model, valSet),
        )
    }

    companion object {
        /** モデルの平均二乗誤差（degree 空間）。 */
        fun mse(model: EvaluatorModel, samples: List<Sample>): Float {
            var acc = 0.0
            var cnt = 0
            for (s in samples) {
                val pred = predictVector(model, s.features)
                for (k in pred.indices) {
                    val d = pred[k] - s.labels[k]
                    acc += d.toDouble() * d
                    cnt++
                }
            }
            return (acc / cnt).toFloat()
        }

        /** features 配列のまま予測（ラベル順 = [DatasetBuilder.LABEL_TYPES]）。 */
        fun predictVector(model: EvaluatorModel, features: FloatArray): FloatArray {
            val f = toPerformanceFeatures(features)
            val byType = model.predict(f)
            return FloatArray(DatasetBuilder.LABEL_TYPES.size) { k ->
                byType[DatasetBuilder.LABEL_TYPES[k]] ?: 0f
            }
        }

        fun toPerformanceFeatures(v: FloatArray): ai.pianisticism.domain.PerformanceFeatures =
            ai.pianisticism.domain.PerformanceFeatures(
                onsetErrorMs = v[0], tempoDriftPct = v[1], lrBalanceDb = v[2], restRecoveryMs = v[3],
                pedalOverlapMs = v[4], ioiVarianceMs = v[5], velocityMean = v[6], leapHesitationMs = v[7],
                dynamicRangeDb = v[8], phrasingNaturalness = v[9],
            )
    }
}
