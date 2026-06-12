---
title: 演奏の聴き取りと ML チューニング
---

# 演奏の聴き取りと ML チューニング

マイクで聴いたピアノ演奏から改善要求点（崩れ・音楽性・工夫の余地）を推定するパイプラインは、モックではなく実装になっています。このページでは「音をどう聴き分けるか」と「評価モデルをどう学習・単体評価するか」を説明します。

## 全体像

```mermaid
flowchart LR
    MIC["AudioRecord（リングバッファ）"] --> ONSET["OnsetDetector（スペクトラルフラックス）"]
    ONSET --> FEAT["AudioFeatureExtractor（拍格子・声部・強弱）"]
    FEAT --> MODEL["TrainedEvaluator（学習済み MLP）"]
    MODEL --> COMPOSE["EvaluationComposer（曲の難所でゲート）"]
    COMPOSE --> OUT["Evaluation(score, targets)"]
```

コードは Gradle モジュールで分かれています。

| モジュール | 内容 |
|---|---|
| `:core`（純 Kotlin/JVM） | `domain`（モデルと seam）、`analysis`（FFT / YIN ピッチ / オンセット検出 / 特徴量 / 学習済みモデル推論）、`synth`（学習データ生成用の演奏シンセサイザ） |
| `:mltuning`（純 JVM） | データセット収集 → 学習 → 学習結果の単体評価 |
| `:app`（Android） | マイク入力（`MicMusicPerformanceInputSource`）と UI。`AppGraph` が本物とフォールバックを束ねる |

Android に依存しない `:core` にすべての解析を置いてあるため、**アプリを起動せずに JVM だけで聴き取り・評価の実験と検証がすべて回ります**。

## 音をどう聴き分けるか（analysis）

マイク 1 本のモノラル PCM（16kHz）から、次の手順で発音列を起こします。

1. **オンセット検出**: STFT のスペクトラルフラックス（正方向の変化量）のピークを適応しきい値で拾う。減衰中の余韻の唸りを発音と誤認しないよう、「直後にエネルギーのピークが立ち上がる」ことを条件にする。
2. **発音ごとの属性**: 打鍵直後のピーク RMS（タッチの強さ）、YIN による支配的ピッチ、低域/高域フラックス比（左手/右手レジスタの代理）、次の発音までに音が切れたか（ペダル濁りの代理）。
3. **拍格子への当てはめ**: IOI（発音間隔）から tatum（最小拍単位）を推定し、±20% を走査して格子残差が最小になる値へ精密化する。休符後の出遅れのような「数拍分の間」の測定では、テンポ推定誤差が拍数倍に増幅されるため、この精密化が効く。

そこから `PerformanceFeatures` の 10 特徴量（拍ずれ・テンポドリフト・声部バランス・休符後の遅れ・ペダル重なり・連打ばらつき・平均/レンジ音量・跳躍前の間・フレーズ自然さ）を計算します。

モノラル音響ならではの制約に注意してください。

- 両手の同時打鍵は 1 つのオンセットに融合する。声部バランスはオンセット単位の分類ではなく**帯域エネルギー比**で測る。
- どちらかの手が鳴り続けていると「休符」は観測できない。休符後の出遅れは旋律ストリーム（高音域）の長い空白で測る。

## 評価モデルの学習（mltuning）

`Evaluator`（特徴量 → 観点ごとの degree 0..1）は手書きルールではなく、学習した小さな MLP（隠れ層 1）です。教師データは実録音ではなく、**故障注入つき演奏シンセサイザ**で作ります。

- `synth/ScoreLibrary` が休符・跳躍・連打・両手バランスなど「各観点が起きる場面」を必ず含む小品を生成する。
- `synth/PerformanceRenderer` が、人間らしい揺らぎ（ルバート・フレーズの山・微小ジッタ）を持つきれいな演奏をベースに、`ImprovementRequestType` ごとの問題を degree に比例して物理的に注入する（例: 休符後の発音を 100〜200ms 遅らせる、右手を 9dB 沈める、減衰を伸ばして濁らせる）。
- 注入した degree がそのまま教師ラベル。特徴量はアプリと**同一の** `AudioFeatureExtractor` で抽出するので、学習時と推論時の定義ズレがない。

ワークフロー（すべてアプリ非依存）:

```sh
cd androidapp
./gradlew :mltuning:generateDataset   # 合成演奏 → 特徴量 CSV（build/dataset/）
./gradlew :mltuning:trainModel        # MLP を学習し :core のリソースへ書き出す
./gradlew :mltuning:test              # ホールドアウトでの単体評価（品質ゲート）
```

学習済みモデルはテキスト形式で `core/src/main/resources/ai/pianisticism/analysis/evaluator-model.txt` にコミットされ、アプリはこれを読むだけです（端末上で学習はしない）。

## 学習結果の単体評価

`:mltuning:test` の `TrainedModelEvaluationTest` が、学習とは別 seed のホールドアウトデータをその場で合成して同梱モデルを検証します。

| 指標 | 内容 | 基準 |
|---|---|---|
| degree MAE | 観点ごとの程度の平均絶対誤差 | < 0.18 |
| 相関 | 観点ごとの予測と真値の Pearson 相関 | 弱い観点が 2 つ以下 |
| トップ観点一致率 | 単一の強い問題を注入したとき最上位観点として言い当てる率 | ≥ 50%（カテゴリ一致 ≥ 60%） |
| 過剰検知 | きれいな演奏に対する最大 degree の平均 | < 0.5 |

参考: 現行モデルの実測は MAE ≈ 0.13、トップ観点一致 ≈ 81%、カテゴリ一致 ≈ 89%、きれいな演奏の最大 degree ≈ 0.12。`ROOM_FOR_EXPRESSION` のような繊細な観点は相関が弱く、これは意図的に許容しています（演奏中に止める対象ではなく、弾き終えた後の提案だから）。

## アプリへの組み込み

`data/AppGraph.kt` が唯一の差し替え点です。

- 入力: `MicMusicPerformanceInputSource`。`startListening()`〜`stopListening()` の間 AudioRecord でリングバッファに録りため、`capture(durationSec)` が直近 N 秒を返す。レッスン/自主練習の ViewModel が演奏区間の開始・終了で合図する。
- 権限が無い・マイクが取れない場合は audio なしの capture になり、`AudioFeatureExtractor` が従来の `MockFeatureExtractor` にフォールバックする（アプリは止まらない）。
- 評価: `TrainedEvaluator`。曲が持つ `TechnicalElement` に整合しない観点を出さないゲーティングとスコア化は、モック評価器と共通の `EvaluationComposer`（domain）。

会話音声（`VoiceSession`）とピアノ演奏評価のパイプラインは引き続き別物です。混ぜません。
