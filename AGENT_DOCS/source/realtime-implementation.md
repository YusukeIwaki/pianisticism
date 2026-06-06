# リアルタイム実装フレームワークと推奨スタック（原典: deep-research-report.md ②③）

## 層を分ける

「ひとつのSDKで全部」ではなく、**低遅延入力層 / ローカル推論層 / 会話コーチ層 / 同期配信層**を分離する。

| スタック | 向く用途 | 遅延期待 | プライバシー | 使うべき用途 |
|---|---|---|---|---|
| **Gemini Live API** | 音声・映像・テキストの自然会話コーチ | 低遅延・会話速度（具体ms未公開） | ストリームをクラウドへ送る前提 | 音声コーチ、会話FB、セッション要約、必要時の映像相談 |
| **Android: Oboe + AAudio + AMidi** | 低遅延音声/MIDIのネイティブ処理 | `audio.pro` で round-trip 20ms以下、`audio.low_latency` 出力45ms以下目安 | 高（オンデバイス完結可） | 打鍵イベント取得、クリック同期、リアルタイム採点、Android展開 |
| **Apple: AVAudioSession / Core MIDI / Core ML / Vision** | iOSの低変動な音・MIDI・姿勢推論 | バッファ時間設定可（ms機種依存・未明示） | 非常に高（Core ML 完全オンデバイス） | iOS MVPの核。音声解析・MIDI・手ポーズ・ローカル評価 |
| **MediaPipe + LiteRT** | クロスプラットフォームの軽量CV/ML | オンデバイス低遅延向け（ms未公開） | 高 | Android側の手・姿勢・簡易CV |
| **WebRTC + LiveKit / Pipecat** | 音声/映像のリアルタイム転送 | ネットワーク依存 | リレー/録画設計次第 | クラウド会話、遠隔レッスン、多人同期 |
| **Meta Presence Platform / Hand Tracking** | MR/VRの鍵盤オーバーレイ・身体UI | ms未公開 | ローカル中心に設計可 | 将来のMR姿勢ガイド・指番号誘導 |

**要点**: ループを分ける。MIDI/音声→拍・音価・ベロシティ→UI のループはローカル完結。クラウドは「要約された事実」をもとに自然言語変換と対話（例:「左手が3拍目で前のめり。まず左手だけ2小節ループ」）に使う。

モデルは「**完全自動採譜器ではなく練習診断器**」として設計。MIDI接続時はMIDIを真実源に、非MIDI時は軽量AMT（Spotify Basic Pitch 等）を**補助**として使う。pYIN は単旋律F0向けで、ポリフォニックなピアノ全体の主軸評価には不向き。

## Gemini Live API の事実（公式ドキュメントより）

`https://ai.google.dev/gemini-api/docs/live-api`

- 転送: ステートフルな **WebSocket(WSS)**
- 入力音声: **16-bit PCM / 16kHz / mono / little-endian**
- 出力音声: **16-bit PCM / 24kHz / mono / little-endian**
- **native speech-to-speech**（別個の STT/TTS 不要）
- **割り込み(barge-in)** 対応、ユーザはいつでも遮れる
- 入力・出力の **文字起こし(transcription)** 取得可
- **tool/function calling・text 入力**対応、画像(JPEG, ≤1FPS)も
- セッションは WebSocket で管理

→ 現行コードでは `VoiceSession` インターフェース＋ `GeminiLiveVoiceSession` スタブとして反映。Gemini Live を使うとオンデバイス STT/TTS は不要になり、`AudioRecord`(16kHz送信)+`AudioTrack`(24kHz再生)+WSS に置き換わる。

## 推奨スタック（iOS MVP 前提・原典）

ネイティブ iOS + 共通C++評価コア + クラウド会話レイヤーの三層。

| 層 | 推奨 | 理由 |
|---|---|---|
| クライアントUI | SwiftUI（+ 必要箇所のみ UIKit/Metal） | 速度と保守性 |
| 音声I/O | AVAudioSession / AVAudioEngine | バッファ制御・低遅延 |
| MIDI | Core MIDI | ハード鍵盤を真実源に |
| 手/姿勢 | Vision の hand pose（Android将来は MediaPipe） | オンデバイスで速度/プライバシー |
| ローカル評価器 | C++/Swift で onset・IOI・velocity・pedal・voice-balance を算出 | MIDI時は学習モデルより正確・説明可能 |
| 音声フォールバック | 軽量AMT（Basic Pitch系）補助、pYINは単旋律限定 | アコースティック向け最低限判定 |
| 会話コーチ | Gemini Live API | 音声対話・バージイン・音声/画像/テキスト |
| 同期/遠隔 | WebRTC / LiveKit系 | 遠隔レッスン・多人同期へ拡張 |
| Android将来版 | Oboe + AAudio + AMidi + LiteRT/MediaPipe | 低遅延とNPU活用 |

> ※ 本プロジェクトは **Android / Jetpack Compose / Kotlin** で実装。評価コアは Kotlin の `domain/` + `mock/`。当初の C++ コア案は不採用。

データ設計: 巨大なエンドツーエンドモデルより、**教師ラベル付き「故障点イベント」収集**を優先（「どの小節で、どの手が、どう崩れ、どう直したか」）。防御力は汎用採譜器でなくこのラベル体系にある。

## 推奨アーキテクチャ（原典の Mermaid）

```mermaid
flowchart TD
    A[Student] --> B[iPhone / iPad App]
    B --> C1[Core MIDI Input]
    B --> C2[AVAudioEngine Mic Input]
    B --> C3[Camera Input]
    C1 --> D[Local Scoring Core]
    C2 --> D
    C3 --> E[Local Vision / Hand Pose]
    D --> F[Timing / Rhythm Metrics]
    D --> G[Dynamics / Balance Metrics]
    D --> H[Tempo / Score Alignment]
    E --> I[Posture / Hand-shape Alerts]
    F --> J[Practice State Machine]
    G --> J
    H --> J
    I --> J
    J --> K[On-screen Feedback]
    J --> L[Loop / Slowdown / Hand-separate Suggestions]
    J --> M[Session Summary]
    M --> N[Optional Cloud Coach via Gemini Live]
    N --> O[Voice / Text Coaching]
    B --> P[Backend]
    P --> Q[Auth / Entitlements]
    P --> R[Lesson Content]
    P --> S[Teacher Dashboard]
    P --> T[Opt-in Clip Storage]
```
