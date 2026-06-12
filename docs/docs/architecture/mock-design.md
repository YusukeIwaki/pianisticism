---
title: モック設計と単体評価
---

# モック設計と単体評価

モック設計の目的は、実装が難しい音響解析や AI 応答を雑に隠すことではありません。本番と同じ外殻を先に固定し、UI、ViewModel、レッスン状態機械、記録の流れを壊さずに中身を育てることです。

特にリアルタイム音声評価は、Android 端末、マイク、音声分類、特徴量抽出、評価、先生発話を一体化すると単体試験できなくなります。domain 側に純粋なイベントパイプラインを置き、Android や MCP ツールはその入出力を接続する薄い層にします。

## 現在の seam と実装状況

単発診断の各境界は次の状態です（入力〜評価は実装済み。[演奏の聴き取りと ML チューニング](./listening-and-ml.md) 参照）。

| 境界 | 現在の実装 | モックの位置づけ |
|---|---|---|
| `MusicPerformanceInputSource` | `MicMusicPerformanceInputSource`（AudioRecord） | `MockMusicPerformanceInputSource` はテスト用に残存 |
| `FeatureExtractor` | `AudioFeatureExtractor`（音響解析） | `MockFeatureExtractor` はマイク不可時のフォールバック兼テスト用（seed 再現） |
| `Evaluator` | `TrainedEvaluator`（学習済み MLP） | `MockEvaluator` はモデル欠落時のフォールバック。ゲートとスコア化は `EvaluationComposer` を共有 |
| `AiCoach` | モックのまま | `MockAiCoach`: `CoachInput` に対して先生スタイル別テンプレートを返す |
| `PracticeJournalWriter` | モックのまま | `MockPracticeJournalWriter`: 観測された改善要求点から日誌文面を生成する |

この構造は、単発診断には十分です。ストリーミング評価を追加する場合は、同じ方針で「時系列の入力」と「イベントの出力」を明示します。

## 将来のストリーミング境界

追加するなら、次のような境界を domain に置きます。

```kotlin
data class AudioFrame(
    val timestampMs: Long,
    val sampleRateHz: Int,
    val pcm16: ShortArray,
)

enum class AudioScene { PIANO, SPEECH, NOISE, MIXED, SILENCE }

data class ClassifiedAudioFrame(
    val frame: AudioFrame,
    val scene: AudioScene,
    val confidence: Float,
)

sealed interface LessonObservationEvent

data class ImprovementObservationEvent(
    val atMs: Long,
    val target: ImprovementRequestTarget,
    val confidence: Float,
    val source: ObservationSource,
) : LessonObservationEvent

enum class ObservationSource {
    ABSOLUTE_DISORDER,
    IDEAL_COMPARISON,
    REQUEST_COMPLIANCE,
}
```

実装時は `ShortArray` の等価性に注意が必要です。テストで値比較しやすくするなら、PCM そのものを domain イベントに保持し続けず、frame id と統計量だけを渡す設計にしても構いません。

## モック実装の種類

| モック | 役割 |
|---|---|
| `ScriptedAudioFrameSource` | 時刻つきの piano / speech / noise フレームを決め打ちで流す |
| `MockAudioSceneClassifier` | フレームの script label をそのまま分類結果にする |
| `ScriptedStreamingFeatureExtractor` | 指定した時刻に特徴量変化を出す |
| `MockAbsoluteDisorderDetector` | 連続窓、閾値、クールダウンを検証できるイベント検出器 |
| `MockIdealPerformanceEvaluator` | 曲区間や先生プロファイルに応じて長めの評価結果を出す |
| `MockRequestComplianceEvaluator` | 指摘前後の特徴量差分から `ComplianceResult` を出す |

重要なのは、モックでも「ピアノ音だけから出る事実」と「先生スタイルを反映した判断」を分けることです。絶対的な乱れの検出モックには `TeacherStyle` を渡しません。先生スタイルは、イベントを止めて言うか、後で言うか、どういう言葉にするかの段階で使います。

## テストしたいこと

ストリーミング評価の単体試験は、UI ではなく domain のイベント列に対して書きます。

| テスト | 期待 |
|---|---|
| piano フレームだけが流れる | ピアノ評価パイプラインに入る |
| speech / noise フレームだけが流れる | 改善要求イベントは出ない |
| piano と speech が重なる | 低信頼度、または `NOT_OBSERVABLE` になる |
| 1窓だけ崩れる | 連続検出条件を満たさずイベントが出ない |
| 連続して崩れる | `ImprovementObservationEvent` が1件出る |
| 同じ崩れが続く | クールダウン中は重複イベントを出さない |
| 先生スタイルを変える | 絶対的な乱れの検出結果は変わらない |
| 先生の要求後に指標が改善する | `ComplianceResult.IMPROVED` になる |
| 対象区間を弾かない | `NOT_OBSERVABLE` になる |

このテスト群が通れば、Android の `AudioRecord` をまだ接続していなくても、レッスン判断のロジックを育てられます。

## MCP ツールとして作る場合

MCP ツールを作るなら、domain コアを置き換えるのではなく、単体評価用の外部ラッパーにします。

```mermaid
flowchart LR
    FIX["fixture wav/json"] --> MCP["MCP evaluation tool"]
    MCP --> CORE["domain streaming core"]
    CORE --> JSON["events json"]
```

この形なら、Android アプリと同じ評価コアを使いながら、CI や手元評価で fixture を流せます。MCP ツール固有の入出力に評価ロジックを閉じ込めると、アプリ本体の ViewModel やレッスン記録から再利用できなくなるため避けます。

## 段階的な実装順

1. domain に時系列イベントモデルを追加する。
2. scripted fixture で `AudioScene` と特徴量を流せるテスト用 source を作る。
3. 絶対的な乱れの detector を作り、先生スタイル非依存をテストする。
4. `LessonRules` に「イベントを止めて指摘するか」の判断を移す。
5. `CoachRequest` と `ComplianceResult` を追加し、指摘前後の改善をテストする。
6. Android の `AudioRecord`、音声分類器、実特徴量抽出を順番に接続する。

この順序なら、リアルタイム音声処理が未完成でも、レッスン体験・記録・単体評価を先に固められます。
