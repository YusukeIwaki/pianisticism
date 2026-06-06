# Pianisticism

目標と現状のギャップを埋める **AIピアノレッスン** アプリのプロトタイプ（Android / Jetpack Compose、パッケージ `ai.pianisticism`、Pixel 10 想定）。

「正誤判定」ではなく、教師が「ここを言いたい」と思う点 **＝改善要求点（崩れ / 音楽性 / 工夫の余地）** を示し、対話で直し方まで返すことを狙う。特徴量抽出・評価関数・AIの入出力・音声は **すべてモック** で、インターフェースの裏に隠れており個別に実物へ差し替えられる。

## 主要なユースケース

1. **初期設定** — いつまでに / なんの曲を / どのスタイルで教わるか / 先生のスタイルを選ぶ。
2. **計画生成** — 曲分析（IMSLP想定）と締切・先生スタイルから計画を立てる。中間目標（全体期間の半分で一通り弾ける）を置き、前半=基礎・部分、後半=通し・雰囲気調整に分ける。
3. **自主練習** — 先生なしで練習し、記録を残す。
4. **レッスン**（音声中心の対話）— 会話 → ギャップ分析 → メニュー提示 → 練習。先生は崩れを検出すると演奏を止めて指摘し、無視されると機嫌が下がる。生徒は反論・ディスカッションもできる。「レッスン終了」は確認ダイアログ経由（誤操作防止）、3分間無活動でも確認の上で自動終了。先生は指摘内容・重点箇所を記録する。

## 構成

```
androidapp/                   Android アプリ（Gradle プロジェクト）
  app/src/main/java/ai/pianisticism/
    domain/                   モデル・計画/ギャップ分析・レッスンルール（純粋ロジック）
    mock/                     モック層（曲ライブラリ・特徴量・評価・対話・上達）
    data/                     インメモリ Repository と依存グラフ AppGraph
    ui/                       Compose 画面・ナビ・テーマ・アプリ内音声(TTS + SpeechRecognizer)
  app/src/test/java/ai/pianisticism/   JVM ユニットテスト
docs/                         Docusaurus 設計ドキュメント（Mermaid 図つき）
```

### 差し替え可能なモック層

`DiagnosisEngine`（観測→評価）と対話・音声を、それぞれ interface の裏に隠す。各 interface を実物に置き換えれば本番化できる。

| interface | 役割 | モック | 本番の差し替え先 |
|---|---|---|---|
| `MusicPerformanceInputSource` | 音楽（ピアノ演奏）の入力源。現状はマイクで聴くだけ（MIDIではない） | 合成キャプチャ | `AudioRecord` + 音響解析 |
| `FeatureExtractor` | 生データ→特徴量 | 熟練度に応じた乱数（seedで再現可） | 実際の音響特徴量抽出 |
| `Evaluator` | 特徴量→スコア＋改善要求点（崩れ/音楽性/工夫） | 曲の難所に整合する改善要求点を生成 | 改善要求点の分類モデル |
| `AiCoach` | 状況→先生の発話テキスト | 人格別のテンプレート対話 | LLM |
| `VoiceSession` | 音声入出力の境界（話す/聴く） | `MockVoiceSession`（TTS + SpeechRecognizer、アプリ内完結） | `GeminiLiveVoiceSession`（Gemini Live, WSS speech-to-speech） |

## ビルドと検証

```sh
export JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home
export ANDROID_HOME=/opt/homebrew/share/android-commandlinetools

cd androidapp
./gradlew :app:assembleDebug        # APK ビルド
./gradlew :app:testDebugUnitTest    # ユニットテスト
```

ツールチェイン: AGP 8.9.1 / Gradle 8.11.1 / Kotlin 2.2.21 / Compose BOM 2026.04.01 / compileSdk 36 / minSdk 26。

## 設計ドキュメント

```sh
cd docs && npm install && npm run start   # ローカルプレビュー
```

概念モデル・各ユースケース・アーキテクチャ・指摘観点カタログを Mermaid 図つきで `docs/docs/` に収録。
