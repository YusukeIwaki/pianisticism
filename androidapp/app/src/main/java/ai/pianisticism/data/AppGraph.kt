package ai.pianisticism.data

import ai.pianisticism.analysis.AudioFeatureExtractor
import ai.pianisticism.analysis.TrainedEvaluator
import ai.pianisticism.audio.MicMusicPerformanceInputSource
import ai.pianisticism.domain.AiCoach
import ai.pianisticism.domain.DiagnosisEngine
import ai.pianisticism.domain.Evaluator
import ai.pianisticism.domain.PracticeJournalWriter
import ai.pianisticism.mock.MockAiCoach
import ai.pianisticism.mock.MockEvaluator
import ai.pianisticism.mock.MockFeatureExtractor
import ai.pianisticism.mock.MockPracticeJournalWriter
import android.util.Log

/**
 * 簡易な依存グラフ（DIフレームワーク無し）。各層を差し替える際の単一の差し替え点。
 *
 * 入力〜評価は実装済みの本物を使う:
 * - 入力: [MicMusicPerformanceInputSource]（AudioRecord リングバッファ）
 * - 特徴量: [AudioFeatureExtractor]（オンセット/ピッチ/拍格子解析）。
 *   マイクが使えない場合は [MockFeatureExtractor] にフォールバック
 * - 評価: [TrainedEvaluator]（:mltuning で学習し :core に同梱したモデル）。
 *   モデルリソースが無いビルドでは [MockEvaluator] にフォールバック
 *
 * AiCoach / PracticeJournalWriter は引き続きモック（将来 LLM に差し替え）。
 */
object AppGraph {
    private const val TAG = "AppGraph"

    val repository: SessionRepository by lazy { SessionRepository() }

    val diagnosisEngine: DiagnosisEngine by lazy {
        DiagnosisEngine(
            inputSource = MicMusicPerformanceInputSource(),
            extractor = AudioFeatureExtractor(fallback = MockFeatureExtractor()),
            evaluator = evaluator,
        )
    }

    private val evaluator: Evaluator by lazy {
        try {
            TrainedEvaluator()
        } catch (e: Exception) {
            Log.w(TAG, "trained evaluator unavailable, falling back to mock", e)
            MockEvaluator()
        }
    }

    val aiCoach: AiCoach by lazy { MockAiCoach() }

    /** 自主練習の書記（練習日誌の自動生成）。 */
    val journalWriter: PracticeJournalWriter by lazy { MockPracticeJournalWriter() }
}
