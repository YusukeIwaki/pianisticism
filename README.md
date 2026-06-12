# Pianisticism

目標と現状のギャップを埋める **AIピアノレッスン** アプリのプロトタイプ（Android / Jetpack Compose、パッケージ `ai.pianisticism`、Pixel 10 想定）。

「正誤判定」ではなく、教師が「ここを言いたい」と思う点 **＝改善要求点（崩れ / 音楽性 / 工夫の余地）** を示し、対話で直し方まで返すことを狙う。**演奏の聴き取り（マイク→音響解析→特徴量）と評価（学習済みモデル）は実装済み**。AI 対話と会話音声はモックで、インターフェースの裏に隠れており個別に実物へ差し替えられる。

## 主要なユースケース

1. **初期設定** — いつまでに / なんの曲を / どのスタイルで教わるか / 先生のスタイルを選ぶ。
2. **計画生成** — 曲分析（IMSLP想定）と締切・先生スタイルから計画を立てる。中間目標（全体期間の半分で一通り弾ける）を置き、前半=基礎・部分、後半=通し・雰囲気調整に分ける。
3. **自主練習** — 先生なしで生徒主体に練習。AI は監視せず、終了時に**練習日誌を自動生成**（会議の自動議事録に近い）。本人メモ・見てほしい箇所を軽く追記して保存し、次回レッスンの文脈になる。
4. **レッスン**（音声中心の対話）— 会話 → ギャップ分析 → メニュー提示 → 練習。先生は崩れを検出すると演奏を止めて指摘し、無視されると機嫌が下がる。生徒は反論・ディスカッションもできる。「レッスン終了」は確認ダイアログ経由（誤操作防止）、3分間無活動でも確認の上で自動終了。先生は指摘内容・重点箇所を記録する。

## 構成

```
androidapp/                   Gradle プロジェクト（3 モジュール）
  core/src/main/java/ai/pianisticism/
    domain/                   モデル・計画/ギャップ分析・レッスンルール（純粋ロジック・Android 非依存）
    analysis/                 音響解析（FFT/YINピッチ/オンセット検出→特徴量）と学習済み評価器
    synth/                    学習データ生成用の演奏シンセサイザ（故障注入つき）
  mltuning/                   ML パイプライン（データセット収集→学習→モデル単体評価）
  app/src/main/java/ai/pianisticism/
    audio/                    マイク入力（AudioRecord リングバッファ）
    mock/                     モック層（曲ライブラリ・対話・上達・フォールバック用の特徴量/評価）
    data/                     インメモリ Repository と依存グラフ AppGraph
    ui/                       Compose 画面・ナビ・テーマ・アプリ内音声(TTS + SpeechRecognizer)
docs/                         Docusaurus 設計ドキュメント（Mermaid 図つき）
```

### interface と実装の対応

`DiagnosisEngine`（観測→評価）と対話・音声を、それぞれ interface の裏に隠す。残りの interface も実物に置き換えれば本番化できる。

| interface | 役割 | 現在の実装 | 今後の差し替え先 |
|---|---|---|---|
| `MusicPerformanceInputSource` | 音楽（ピアノ演奏）の入力源。マイクで聴く（MIDIではない） | ✅ `MicMusicPerformanceInputSource`（AudioRecord） | — |
| `FeatureExtractor` | 演奏 PCM→特徴量 | ✅ `AudioFeatureExtractor`（オンセット/ピッチ/拍格子解析。マイク不可時はモックにフォールバック） | — |
| `Evaluator` | 特徴量→スコア＋改善要求点（崩れ/音楽性/工夫） | ✅ `TrainedEvaluator`（`:mltuning` で学習した MLP） | 実録音データで再学習 |
| `AiCoach` | 状況→先生の発話テキスト | 人格別のテンプレート対話（モック） | LLM |
| `PracticeJournalWriter` | 自主練習の書記（練習日誌を自動生成・中立） | テンプレ生成（モック） | LLM |
| `VoiceSession` | 音声入出力の境界（話す/聴く） | `MockVoiceSession`（TTS + SpeechRecognizer、アプリ内完結） | `GeminiLiveVoiceSession`（Gemini Live, WSS speech-to-speech） |

### AI レッスンモデルの学習と単体評価

評価モデルはアプリを動かさずに育てられる（詳細は `docs/docs/architecture/listening-and-ml.md`）。

```sh
cd androidapp
./gradlew :mltuning:generateDataset   # データセット収集（故障注入つき合成演奏 → 特徴量CSV）
./gradlew :mltuning:trainModel        # 学習 → :core のリソースへモデルを書き出し
./gradlew :mltuning:test              # ホールドアウトでの単体評価（MAE / トップ観点一致率 / 過剰検知）
```

## ビルドと検証

```sh
export JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home
export ANDROID_HOME=/opt/homebrew/share/android-commandlinetools

cd androidapp
./gradlew :app:assembleDebug        # APK ビルド
./gradlew :app:testDebugUnitTest    # アプリのユニットテスト
./gradlew :core:test                # 音響解析・シンセサイザのテスト
./gradlew :mltuning:test            # 学習済みモデルの単体評価
```

ツールチェイン: AGP 8.9.1 / Gradle 8.11.1 / Kotlin 2.2.21 / Compose BOM 2026.04.01 / compileSdk 36 / minSdk 26。

## 設計ドキュメント

```sh
cd docs && npm install && npm run start   # ローカルプレビュー
```

概念モデル・各ユースケース・アーキテクチャ・指摘観点カタログを Mermaid 図つきで `docs/docs/` に収録。
