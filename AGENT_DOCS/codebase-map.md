# コードベース地図（エージェント向け）

設計思想・ユースケース・概念モデルは **Docusaurus ドキュメント（`docs/docs/`）** が一次情報。ここではコードの所在と「どこを触れば何が変わるか」を補う。

パッケージは `ai.pianisticism`（`androidapp/app/src/main/java/ai/pianisticism/`）。

```
domain/    純粋ロジックとモデル（Android 非依存・テスト対象）
mock/      モック実装（特徴量・評価・対話・上達・曲ライブラリ）
data/      インメモリ Repository と依存グラフ AppGraph
ui/        Compose 画面・ナビ・テーマ・音声(VoiceSession)
```

## 差し替え可能な5つの seam（interface → モック → 本番）

| interface（domain） | 役割 | モック | 本番の差し替え先 |
|---|---|---|---|
| `MusicPerformanceInputSource` | 音楽（ピアノ演奏）の入力源。**現状はマイクで聴くだけ。MIDI ではない** | `MockMusicPerformanceInputSource` | `AudioRecord` + 音響解析 |
| `FeatureExtractor` | 生データ→`PerformanceFeatures` | `MockFeatureExtractor`（seed 再現可） | 実音響特徴量抽出 |
| `Evaluator` | 特徴量→`Evaluation`（`ImprovementRequestTarget` 群＋スコア） | `MockEvaluator` | 改善要求点の分類モデル |
| `AiCoach` | 状況→`CoachTurn`（先生の発話テキスト） | `MockAiCoach`（人格別テンプレート） | LLM |
| `VoiceSession` | 音声入出力の境界（話す/聴く） | `MockVoiceSession`（TTS + SpeechRecognizer、アプリ内完結） | `GeminiLiveVoiceSession`（スタブ有り） |

- 上3つは `DiagnosisEngine`（`domain/Engine.kt`）が合成。
- **差し替えの単一窓口は `data/AppGraph.kt`**（`DiagnosisEngine` と `AiCoach` を生成）。
- `VoiceSession` は Context/権限が要るので UI 層の `ui/Voice.kt#rememberVoiceSession()` で生成。`GeminiLiveVoiceSession`（`ui/GeminiLiveVoiceSession.kt`）は Gemini Live の音声仕様（WSS / 16kHz PCM in / 24kHz PCM out / speech-to-speech）をコメント化した TODO スタブ。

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
- 記録: `data/SessionRepository.kt`（インメモリ、プロセス生存中のみ）。`LessonRecord` / `PracticeSession`。
- 画面遷移: `ui/Navigation.kt`（setup/home/lesson/self/plan/history）。`MainActivity.kt` は `enableEdgeToEdge` + `configChanges` で回転対応。

## よくある変更の入口

- 曲を追加 → `mock/MockLibrary.kt`
- 改善要求点の種類を追加 → `domain/ImprovementRequests.kt`（enum）＋ `mock/MockEngine.kt`（`MockEvaluator` の候補生成）＋ `docs/docs/improvement-requests.md`
- 先生の人格を調整 → `domain/Models.kt#TeacherStyle`（interruptEagerness / angerSensitivity / throughPlayBias / basicsBias）
- 音声を Gemini Live 化 → `ui/GeminiLiveVoiceSession.kt` を実装し、生成箇所を差し替え（STT/TTS は不要になり AudioRecord/AudioTrack + WSS に置換）
