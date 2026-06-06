package ai.pianisticism.data

import ai.pianisticism.domain.AiCoach
import ai.pianisticism.domain.DiagnosisEngine
import ai.pianisticism.mock.MockAiCoach
import ai.pianisticism.mock.MockEvaluator
import ai.pianisticism.mock.MockFeatureExtractor
import ai.pianisticism.mock.MockMusicPerformanceInputSource

/**
 * 簡易な依存グラフ（DIフレームワーク無し）。
 * モック実装を1か所で束ね、各層を本物に差し替える際の単一の差し替え点にする。
 */
object AppGraph {
    val repository: SessionRepository by lazy { SessionRepository() }

    val diagnosisEngine: DiagnosisEngine by lazy {
        DiagnosisEngine(
            inputSource = MockMusicPerformanceInputSource(),
            extractor = MockFeatureExtractor(),
            evaluator = MockEvaluator(),
        )
    }

    val aiCoach: AiCoach by lazy { MockAiCoach() }
}
