---
title: アーキテクチャ概観
slug: /architecture
---

# アーキテクチャ概観

Pianisticism は、Android / Jetpack Compose で作る AI ピアノレッスンアプリのプロトタイプです。体験を先に固め、技術的に重い中核処理はインターフェースの裏にあるモックで代替し、後から本物へ差し替えられる構造にしています。

このディレクトリでは、現在の作りと評価パイプラインを分けて説明します。

- [レッスン時の AI 入出力](./lesson-ai-io.md): レッスン中に AI が何を入力として受け取り、どのタイミングで指摘・対話・記録を出すか。
- [演奏の聴き取りと ML チューニング](./listening-and-ml.md): マイク音声から改善要求点を推定する実装パイプラインと、評価モデルの学習・単体評価の回し方。
- [モック設計と単体評価](./mock-design.md): 残るモック（AI 対話・音声）と、ストリーミング評価へ拡張する際のモック境界の設計方針。

## 現在の実装範囲

入力〜評価のパイプラインは実装済みです。マイク（`AudioRecord`）で演奏を録りため、オンセット/ピッチ/拍格子の音響解析で特徴量を起こし、学習済みモデル（`:mltuning` で学習）が改善要求点の degree を推定します。AI 対話（`AiCoach` / `PracticeJournalWriter`）と会話音声（`VoiceSession`）はモックのままです。

診断は次の単発パイプラインです。

```mermaid
flowchart LR
    CAP["MicMusicPerformanceInputSource.capture(durationSec)"] --> EXT["AudioFeatureExtractor.extract"]
    EXT --> EV["TrainedEvaluator.evaluate"]
    EV --> OUT["Evaluation(score, features, targets)"]
```

レッスン画面では、演奏区間の開始で録音が始まり（`DiagnosisEngine.startListening()`）、練習の途中で直近数秒の単発診断を走らせ、`Evaluation.interruptible` と `LessonRules.shouldInterrupt()` によって先生が止めて指摘するかを決めます。自主練習では終了時に直近の演奏を一括診断し、練習日誌の下書きを生成します。演奏パッドのタップは進行管理（どこまで弾いたか）のシミュレーションとして残っています。

## 実装構造

アプリは MVVM で構成されています。Compose UI は ViewModel の `StateFlow` を観測し、ViewModel がレッスン状態、練習状態、記録保存、診断呼び出しを束ねます。画面回転などの構成変更で状態が壊れないよう、進行状態は ViewModel 側に保持します。

```mermaid
flowchart TD
    UI["Compose UI"] --> VM["ViewModel + StateFlow"]
    VM --> REPO["SessionRepository"]
    VM --> DE["DiagnosisEngine"]
    VM --> COACH["AiCoach"]
    VM --> JOURNAL["PracticeJournalWriter"]
    UI --> VOICE["VoiceSession"]

    DE --> INPUT["MusicPerformanceInputSource"]
    DE --> FEATURE["FeatureExtractor"]
    DE --> EVALUATOR["Evaluator"]

    INPUT --> REAL1["MicMusicPerformanceInputSource（AudioRecord）"]
    FEATURE --> REAL2["AudioFeatureExtractor（音響解析）"]
    EVALUATOR --> REAL3["TrainedEvaluator（学習済みモデル）"]
    FEATURE -.フォールバック.-> MOCK2["MockFeatureExtractor"]
    COACH --> MOCK4["MockAiCoach"]
    JOURNAL --> MOCK5["MockPracticeJournalWriter"]
```

`VoiceSession` は先生の発話と生徒の声を扱う会話音声の境界です。ピアノ演奏を評価する `MusicPerformanceInputSource` / `FeatureExtractor` / `Evaluator` とは別の責務です。将来 Gemini Live に差し替える場合も、先生との会話音声とピアノ演奏評価のパイプラインは混ぜずに扱います。

## 主要コンポーネント

| コンポーネント | 役割 | 現在の実装 |
|---|---|---|
| `SessionRepository` | 目標、計画、練習日誌、レッスン記録を保持するアプリ内リポジトリ | メモリ上の簡易リポジトリ |
| `DiagnosisEngine` | 入力、特徴量抽出、評価を束ねる単発診断エンジン | `MusicPerformanceInputSource` → `FeatureExtractor` → `Evaluator` |
| `MusicPerformanceInputSource` | ピアノ演奏の入力源。入力は MIDI ではなくマイク | `MicMusicPerformanceInputSource`（AudioRecord リングバッファ） |
| `FeatureExtractor` | 演奏 PCM から `PerformanceFeatures` を生成 | `AudioFeatureExtractor`（オンセット/ピッチ/拍格子解析。マイク不可時はモックへフォールバック） |
| `Evaluator` | 特徴量から `Evaluation` と `ImprovementRequestTarget` を生成 | `TrainedEvaluator`（学習済み MLP）＋ `EvaluationComposer` による曲整合ゲート |
| `AiCoach` | 文脈と診断結果から先生の発話を生成 | 先生スタイル別テンプレート |
| `VoiceSession` | 先生の TTS、生徒の発話認識、聞き取り中状態を扱う | `TextToSpeech` + `SpeechRecognizer` |
| `PracticeJournalWriter` | 自主練習の活動と観測を中立な練習日誌にまとめる | テンプレート生成 |

依存の差し替え窓口は `data/AppGraph.kt` です。`VoiceSession` は Android の `Context` とマイク権限を必要とするため、UI 層の `rememberVoiceSession()` で生成します。

## 主要ドメインモデル

| モデル | 意味 |
|---|---|
| `Goal` | 曲、締切、先生スタイル、学習方針 |
| `Piece` / `Section` / `TechnicalElement` | 曲の構成、区間、難所 |
| `Plan` / `PracticeMenu` / `PracticeTask` | 計画、レッスン内の練習メニュー、具体的な課題 |
| `ProficiencySnapshot` / `GapAnalysis` | 現状熟練度と目標との差分 |
| `PerformanceCapture` | 一定時間の演奏入力を抽象化したキャプチャ |
| `PerformanceFeatures` | タイミング、テンポ、左右バランス、ペダル、強弱、フレーズ自然さなどの特徴量 |
| `Evaluation` | スコア、特徴量、改善要求点の一覧 |
| `ImprovementRequestTarget` | 教師が言いたい観点。崩れ、音楽性、工夫の余地に分類される |
| `CoachInput` / `CoachTurn` | 先生 AI に渡す文脈と、返ってくる発話 |
| `LessonRecord` / `PracticeSession` | レッスン記録と自主練習日誌 |

## モックの考え方

モックは UI を動かすための仮データではなく、本番実装へ差し替えるための外殻を固定する目的で置いています。入力〜評価の 3 つの seam はこの方針どおり実装へ差し替わりました。`MockFeatureExtractor` は今もフォールバック（マイク不可時）とテストの再現性のために残っています。`MockEvaluator` と `TrainedEvaluator` は曲の `TechnicalElement` に整合する改善要求点だけを残すゲーティング（`EvaluationComposer`）を共有しています。

今後、音声ストリーミング評価を追加する場合も同じ方針です。Android の `AudioRecord`、音源分類、特徴量抽出、評価、先生の発話生成を一体化せず、それぞれをテスト可能な境界として分けます。詳しくは [モック設計と単体評価](./mock-design.md) を参照してください。

## 現在の制約

- 診断は演奏区間ごとの単発バッチです。弾いている最中に逐次イベントを出すストリーミング評価はまだありません（演奏中の指摘タイミングは演奏パッドのタップが代理）。
- ピアノ音と人の声・環境音の聞き分け（音源分類）はまだ実装されていません。静かな部屋でピアノだけが鳴っている前提です。
- 評価モデルの教師データは合成演奏です。実録音でのキャリブレーションは今後の課題です（[学習パイプライン](./listening-and-ml.md)はデータ差し替えに対応済み）。
- `AiCoach` / `PracticeJournalWriter` はテンプレートのモックのまま（将来 LLM へ）。
- `VoiceSession` は会話用であり、ピアノ演奏評価用の音響解析エンジンではありません。`GeminiLiveVoiceSession` は将来差し替え先の TODO スタブです。

この制約を前提に、次の段階では「会話音声」と「ピアノ演奏評価」を分離したまま、リアルタイムの観測イベントを追加します。
