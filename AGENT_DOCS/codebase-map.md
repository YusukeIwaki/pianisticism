# コードベース地図（エージェント向け）

設計思想・ユースケース・概念モデルは **Docusaurus ドキュメント（`docs/docs/`）** が一次情報。ここではコードの所在と「どこを触れば何が変わるか」を補う。

パッケージは `ai.pianisticism`。Gradle は 3 モジュール構成（`androidapp/` 配下）。

```
core/      純 Kotlin/JVM（Android 非依存）
  ├ domain/     モデル・seam インターフェース・LessonRules・Planner（テスト対象）
  ├ analysis/   実音響解析: FFT/YIN/オンセット検出（Dsp/Yin/NoteEvents）、
  │             特徴量抽出 AudioFeatureExtractor、学習済み評価器 TrainedEvaluator + EvaluatorModel
  └ synth/      学習データ生成用の演奏シンセサイザ（楽譜 ScoreLibrary・故障注入 PerformanceRenderer・PianoSynth）
mltuning/  ML チューニングパイプライン（純 JVM）: データセット収集→学習→学習結果の単体評価
app/       Android アプリ
  ├ audio/      MicMusicPerformanceInputSource（AudioRecord リングバッファ）
  ├ mock/       モック実装（対話・日誌・上達・曲ライブラリ、特徴量/評価はフォールバック用）
  ├ data/       インメモリ Repository と依存グラフ AppGraph
  └ ui/         Compose 画面・ナビ・テーマ・音声(VoiceSession)
```

## 6つの seam（interface → 実装/モック）

| interface（domain） | 役割 | 現在の実装 | 残るモック/フォールバック |
|---|---|---|---|
| `MusicPerformanceInputSource` | 演奏の入力源。**マイクで聴く。MIDI ではない**。`startListening()/stopListening()` で演奏区間を合図 | `audio/MicMusicPerformanceInputSource`（AudioRecord、直近 N 秒を `capture()`） | `MockMusicPerformanceInputSource`（テスト用） |
| `FeatureExtractor` | PCM→`PerformanceFeatures` | `analysis/AudioFeatureExtractor`（オンセット/ピッチ/拍格子） | `MockFeatureExtractor`（マイク不可時のフォールバック・seed 再現） |
| `Evaluator` | 特徴量→`Evaluation` | `analysis/TrainedEvaluator`（:mltuning で学習した MLP。ゲート/スコア化は `domain/EvaluationComposer` で Mock と共通） | `MockEvaluator`（モデル欠落時） |
| `AiCoach` | 状況→`CoachTurn`（先生の発話テキスト） | モックのまま: `MockAiCoach`（人格別テンプレート） | → LLM |
| `PracticeJournalWriter` | 自主練習の書記（中立・叱責しない） | モックのまま: `MockPracticeJournalWriter` | → LLM |
| `VoiceSession` | 会話音声の境界（話す/聴く） | モックのまま: `MockVoiceSession`（TTS + SpeechRecognizer） | → `GeminiLiveVoiceSession`（スタブ有り） |

- 入力～評価の3つは `DiagnosisEngine`（`domain/Engine.kt`）が合成。ViewModel は演奏区間の開始/終了で `engine.startListening()/stopListening()` を呼ぶ。
- **差し替えの単一窓口は `data/AppGraph.kt`**（`DiagnosisEngine` / `AiCoach` / `PracticeJournalWriter` を生成）。
- `VoiceSession` は Context/権限が要るので UI 層の `ui/Voice.kt#rememberVoiceSession()` で生成。`GeminiLiveVoiceSession`（`ui/GeminiLiveVoiceSession.kt`）は Gemini Live の音声仕様（WSS / 16kHz PCM in / 24kHz PCM out / speech-to-speech）をコメント化した TODO スタブ。

## ML チューニングパイプライン（:mltuning）

アプリを動かさずに Evaluator モデルを育てる・検証するための独立モジュール。詳細は `docs/docs/architecture/listening-and-ml.md`。

```sh
./gradlew :mltuning:generateDataset   # 合成演奏→特徴量CSV（mltuning/build/dataset/）
./gradlew :mltuning:trainModel        # 学習→ core/src/main/resources/.../evaluator-model.txt へ書き出し
./gradlew :mltuning:test              # ホールドアウトでモデルを単体評価（MAE/相関/トップ観点一致/過剰検知）
```

- 教師データは `core/synth` の故障注入シンセサイザで合成（注入 degree = ラベル）。特徴量はアプリと同一の `AudioFeatureExtractor` で抽出するため学習/推論の定義ズレがない。
- 学習済みモデル（テキスト形式）はリポジトリにコミットされ、アプリは読むだけ。**モデルを学習し直したら `:mltuning:test` を必ず通す。**

## 中心概念: 改善要求点（ImprovementRequestTarget）

`domain/ImprovementRequests.kt`。教師が「言いたい点」を3カテゴリ（`ImprovementCategory`）に分割:

- `TECHNICAL`（崩れ）… 直すべき客観的な乱れ。**達成判定を妨げる**。演奏中に止めて指摘。
- `MUSICALITY`（音楽性）… 旋律の歌わせ方・強弱・フレーズ。**達成は妨げない伸びしろ**。演奏中に止めて指摘。
- `REFINEMENT`（工夫の余地）… 「もっと良い弾き方」。**弾き終えた後のコメント**（演奏中に止めない）。

カタログ詳細は `docs/docs/improvement-requests.md`。種類 enum = `ImprovementRequestType`、1件 = `ImprovementRequestTarget(type, degree, measureHint)`。`degree` は 0..1。

## レッスンの状態機械

`ui/screens/LessonViewModel.kt`。状態は `LessonPhase`（GREETING→GAP_ANALYSIS→MENU_PROPOSAL→PRACTICING→FEEDBACK/DISCUSSION→SUMMARY→ENDED）。

- ルールは `domain/LessonRules.kt`: `INACTIVITY_LIMIT_SEC = 180`（3分無活動で確認）、`ACHIEVE_SCORE`、`ACHIEVE_TECHNICAL_CEILING`、`shouldInterrupt`、`moodDeltaOnIgnore`、`isAchieved`（崩れだけが妨げ）。
- 演奏中に止める対象は `Evaluation.interruptible`（= REFINEMENT 以外）。指摘無視で `TeacherMood` 低下。
- 画面 `ui/screens/LessonScreen.kt`。`vm.speak`（先生発話）→ `VoiceSession.speak`、`VoiceSession.recognized`（生徒音声）→ `vm.onUserText`。終了は確認ダイアログ経由（戻るも `BackHandler` で確認）。

## その他の所在

- 計画生成・ギャップ分析・メニュー: `domain/Planner.kt`（`PlanGenerator` / `GapAnalyzer` / `MenuBuilder`）。中間目標は全体期間の半分付近、先生スタイルで前後。
- 熟練度（現状観測のモック）: `mock/MockEngine.kt#MockProgress`。練習/レッスン回数で漸近的に上達、セクション弱点は曲ID×indexで安定。
- 記録: `data/SessionRepository.kt`（インメモリ、プロセス生存中のみ）。`LessonRecord`（レッスン）/ `PracticeSession`（＝練習日誌）。
- **自主練習＝練習日誌**: `ui/screens/SelfPracticeViewModel.kt`（`SelfPracticePhase`: IDLE→PRACTICING→REVIEW→SAVED）。常時監視・叱責せず、終了時に `PracticeJournalWriter` が日誌を自動生成→生徒が本人メモ/見てほしい箇所を軽く追記→保存。設計判断は `AGENT_DOCS/self-practice-positioning.md`、ユーザ向けは `docs/docs/usecases/daily-practice.md`。
- レッスン開始時は直近の `PracticeSession` を `CoachInput.JournalReference` で参照（`LessonViewModel.startIfNeeded`）。口調は「練習記録を見ると…」（常時監視ではない）。
- 画面遷移: `ui/Navigation.kt`（setup/home/lesson/self/plan/history）。`MainActivity.kt` は `enableEdgeToEdge` + `configChanges` で回転対応。

## よくある変更の入口

- 曲を追加 → `mock/MockLibrary.kt`
- 改善要求点の種類を追加 → `domain/ImprovementRequests.kt`（enum）＋ `synth/PerformanceRenderer.kt`（故障注入）＋ `mock/MockEngine.kt`（フォールバック用の候補生成）＋ `docs/docs/improvement-requests.md`。その後 `:mltuning:trainModel` で再学習し `:mltuning:test` を通す
- 評価モデルの精度を上げたい → `core/analysis`（特徴量）か `core/synth`（教師データの質）を改善 → 再学習。`:core:test` の `FeatureSensitivityTest` が「特徴量が観点に感応するか」の入口
- 先生の人格を調整 → `domain/Models.kt#TeacherStyle`（interruptEagerness / angerSensitivity / throughPlayBias / basicsBias）
- 音声を Gemini Live 化 → `ui/GeminiLiveVoiceSession.kt` を実装し、生成箇所を差し替え（STT/TTS は不要になり AudioRecord/AudioTrack + WSS に置換）
