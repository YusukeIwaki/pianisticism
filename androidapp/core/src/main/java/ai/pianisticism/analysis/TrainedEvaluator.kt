package ai.pianisticism.analysis

import ai.pianisticism.domain.Evaluation
import ai.pianisticism.domain.EvaluationComposer
import ai.pianisticism.domain.Evaluator
import ai.pianisticism.domain.PerformanceFeatures
import ai.pianisticism.domain.PracticeContext

/**
 * 学習済みモデル（:mltuning で学習・:core リソースに同梱）による評価器。
 * 特徴量 → 観点ごとの degree を推論し、曲のテクニカル要素でゲートして
 * [Evaluation] に組み立てる（組み立てはモックと共通の [EvaluationComposer]）。
 */
class TrainedEvaluator(
    private val model: EvaluatorModel = EvaluatorModel.loadBundled(),
) : Evaluator {

    override fun evaluate(features: PerformanceFeatures, context: PracticeContext): Evaluation {
        val degrees = model.predict(features)
        return EvaluationComposer.compose(features, context, degrees)
    }
}
