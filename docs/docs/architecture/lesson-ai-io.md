---
title: レッスン時の AI 入出力
---

# レッスン時の AI 入出力

レッスン中の AI は、ひとつの巨大なモデルに全判断を任せるのではなく、決定的に扱える観測・評価と、先生らしい対話生成を分けて構成します。

- 音響評価エンジンは、ピアノ演奏から改善要求点の候補を出す。
- レッスン進行ルールは、候補をいま止めて指摘するか、弾き終えてから言うかを決める。
- `AiCoach` は、その事実を先生の言葉に変換し、生徒との対話を進める。

この分離により、「音のミスを検出した事実」と「スパルタ先生が強く止めるか、寄り添い先生が後で柔らかく言うか」を混ぜずに扱えます。

## 現在の入出力

現在のレッスン実装では、AI の入力は主に次の情報です。

| 入力 | 使い道 |
|---|---|
| `Goal` | 曲、締切、先生スタイル、学習方針を決める |
| `Plan` / `PracticeMenu` | 今日の練習メニューと現在の課題を決める |
| `PracticeContext` | 曲、課題、先生スタイル、試行回数、熟練度を診断へ渡す |
| `Evaluation` | 改善要求点、スコア、特徴量を先生の指摘やフィードバックに使う |
| `PracticeSession` | 直近の自主練習日誌をレッスン開始時の文脈に使う |
| 生徒のテキスト/音声認識結果 | 返答、反論、終了希望、メニュー要求などの会話ルーティングに使う |

出力は `CoachTurn` です。画面には `ChatMessage` として表示され、`VoiceSession.speak()` によって先生の発話として読み上げられます。

現時点では、ピアノ演奏の音声そのものはストリーミング入力されていません。演奏パッドのタップが「弾いている」シミュレーションで、途中と終了時に `DiagnosisEngine.diagnose()` を一回ずつ呼びます。

## 将来の音声入力分離

マイクから入る音は、少なくとも次の3種類に分けて扱います。

| 音 | 扱い |
|---|---|
| ピアノ音 | リアルタイム特徴量抽出と評価に送る |
| 人間の声 | `VoiceSession` 側の音声認識、会話、割り込みに送る |
| 環境音 | 基本的には評価から除外し、必要に応じて「聞き取り不能」状態にする |

最初から完全な音源分離を目指すより、まずは短い窓ごとの音イベント分類で「この区間はピアノ評価に使えるか」を判定するのが現実的です。Android では `AudioRecord` で PCM を継続取得し、音声分類器で piano / speech / noise のラベルと信頼度を付けます。ピアノと声が重なった区間は、評価に使わないか、低信頼度として扱います。

```mermaid
flowchart LR
    MIC["Microphone PCM"] --> CLASSIFY["AudioSceneClassifier"]
    CLASSIFY -->|piano| PIANO["PianoObservationPipeline"]
    CLASSIFY -->|speech| VOICE["VoiceSession / Speech recognition"]
    CLASSIFY -->|noise| NOISE["Noise gate / unusable marker"]
```

この分類器は先生スタイルを入力に取りません。先生によって聞き分け方が変わるのではなく、音響的に何が聞こえたかを安定して返す責務です。

## 2種類の演奏評価

ピアノ音から出す評価は、役割の違う2系統に分けます。

### 1. 絶対的な乱れの検出

これは、講師の特徴を入力に含めないリアルタイムストリーミングのパイプラインです。目的は「いま演奏中に、客観的に崩れたと言えることが起きたか」を検出することです。

入力はピアノ音だけです。短い窓、たとえば 0.5 秒から 4 秒程度の重なり窓で特徴量を更新し、次のような観測を出します。

- 発音タイミングの大きな遅れや走り
- 休符後の入り遅れ
- 跳躍前の不自然な停止
- 打鍵間隔の大きなばらつき
- ペダル濁り
- 意図しない音量の暴れ、または極端に平板な強弱
- ピアノ音としての検出信頼度低下

ここで出るのは、先生の発話ではなく `ImprovementObservationEvent` のような事実イベントです。先生スタイルはこの段階では使いません。

```mermaid
flowchart LR
    PIANO["Piano frames"] --> FE["StreamingFeatureExtractor"]
    FE --> ABS["AbsoluteDisorderDetector"]
    ABS --> EVENT["ImprovementObservationEvent"]
```

同じ崩れが毎フレーム出ると UX が壊れるため、イベントには連続検出条件、信頼度、クールダウンを持たせます。たとえば「2つ以上の連続窓で degree >= 0.45」「同じ種類は8秒以内に再通知しない」のようにします。

### 2. 曲・理想演奏に対する評価

もうひとつは、曲の構成や理想的な弾き方に対して、いまの演奏がどうずれているかを見る評価です。これは先生の特徴が出ます。

入力は、ピアノ音だけではなく、次の文脈を含みます。

- `Piece` の区間、難所、想定小節
- 目標テンポ、課題の対象区間、練習方法
- 先生スタイルと学習方針
- その先生が重視する理想演奏プロファイル
- 直近の指摘や、生徒が見てほしいと言った箇所

評価対象期間は短い窓だけでは足りません。音楽性、フレーズ、声部バランス、テンポ設計は、フレーズ単位、セクション単位、または1テイク全体で見る必要があります。したがって、リアルタイムに途中経過を蓄積しつつ、まとまった境界で評価を確定する設計にします。

```mermaid
flowchart LR
    PIANO["Piano frames"] --> FOLLOW["ScoreFollower / SectionTracker"]
    FOLLOW --> BUF["Phrase and section buffers"]
    BUF --> IDEAL["IdealPerformanceEvaluator"]
    CTX["Piece / task / teacher profile"] --> IDEAL
    IDEAL --> LONG["Long-window Evaluation"]
```

この系統は、演奏中に即座に止める用途にも使えますが、主な価値は「弾き終えた後のフィードバック」と「次の練習課題の提案」です。たとえば、音は合っているが旋律が機械的、伴奏に旋律が埋もれる、先生の方針から見ると通し練習より部分練習に戻すべき、といった判断に使います。

## 先生 AI の判断点

音響評価が出したイベントを、すぐ先生の発話にしないことが重要です。先生の出力は次の段階で決めます。

| 段階 | 入力 | 出力 |
|---|---|---|
| 観測 | ピアノ音、声、環境音 | 音響イベント、特徴量、信頼度 |
| 評価 | 特徴量、曲、課題、理想演奏 | 改善要求点候補、degree、対象区間 |
| レッスン判断 | 改善要求点、先生スタイル、状態機械 | 止める、後で言う、無視する、記録する |
| 発話生成 | 判断結果、生徒との会話文脈 | `CoachTurn` |

「絶対的な乱れ」は先生スタイルなしで検出しますが、「いま止めるか」「どう言うか」は先生スタイルの影響を受けます。スパルタ先生は軽めの崩れでも止めやすく、寄り添い先生は強い崩れだけ止め、音楽性や工夫の余地は弾き終えた後に言う、というように分けます。

## 講師要求が反映されたかの評価

先生が「左手だけメトロノームで合わせよう」「旋律をもっと歌わせて」と出力したあと、その要求が実際に反映されたかを評価するには、発話を単なるテキストで終わらせず、測定可能な `CoachRequest` として記録する必要があります。

合理的な設計は、次の形です。

```mermaid
flowchart LR
    TARGET["ImprovementRequestTarget"] --> REQ["CoachRequest"]
    REQ --> OBS["Next observation window"]
    OBS --> COMP["RequestComplianceEvaluator"]
    COMP --> RESULT["ComplianceResult"]
```

`CoachRequest` は、先生の言葉に加えて、何を観測すれば反映されたと言えるかを持ちます。

| フィールド | 例 |
|---|---|
| `requestId` | 指摘1件を追跡する ID |
| `target` | `LEFT_HAND_RUSH` |
| `instruction` | 左手だけメトロノームで合わせる |
| `expectedMetric` | `onsetErrorMs` と `tempoDriftPct` の低下 |
| `baseline` | 指摘前の特徴量 |
| `observationWindow` | 次の8小節、または次の1テイク |
| `successCriterion` | degree が 0.2 以上下がる、または閾値未満になる |

評価結果は二値にしない方がよいです。音響的に観測できない場合や、生徒がやろうとしたが改善しなかった場合があるためです。

| 結果 | 意味 |
|---|---|
| `ACKNOWLEDGED` | 生徒が返答として受け入れた |
| `ATTEMPTED` | 対象箇所を弾き直した |
| `IMPROVED` | 指標が改善した |
| `UNCHANGED` | 弾き直したが指標は変わらない |
| `WORSE` | 指標が悪化した |
| `NOT_OBSERVABLE` | ノイズ、声の重なり、対象区間未演奏などで判断不能 |

これにより、先生は「言うことを聞いたか」ではなく、「要求した変化が観測されたか」を扱えます。たとえば生徒が反論した場合も、`ACKNOWLEDGED` ではなく `DISCUSSION` として残し、次の観測で改善したかを別に見ます。

## 実装順の提案

1. まず `ImprovementObservationEvent` と `CoachRequest` / `ComplianceResult` を domain モデルとして追加する。
2. Android 非依存のストリーミング評価コアを `Flow` ベースで作り、テストでは scripted frame を流す。
3. 絶対的な乱れの検出だけを先に作る。先生スタイルを入力に入れない。
4. 次に score following / section tracking を入れ、長めの理想比較を追加する。
5. 最後に `AudioRecord` や音声分類器を接続する。MCP ツールを作るなら、このコアを fixture で外部評価するラッパーにする。

参考にした技術的前提:

- Android のマイク PCM 取得は [`AudioRecord`](https://developer.android.com/reference/android/media/AudioRecord) を使う。
- 音声分類は TensorFlow Lite の [Audio classification](https://www.tensorflow.org/lite/inference_with_metadata/task_library/audio_classifier) のような短時間窓モデルで始められる。
- ピアノ音の発音検出・音高推定は Google Magenta の [Onsets and Frames](https://magenta.tensorflow.org/onsets-frames) が代表的な考え方を示している。
- 楽譜位置を追跡する長期評価には、online score following / audio-to-score alignment 系の考え方が必要になる。
