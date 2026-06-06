---
sidebar_position: 5
title: アーキテクチャとモック設計
---

# アーキテクチャとモック設計

ここでは、Pianisticism プロトタイプの実装上の構造を説明します。体験を先に固め、技術的に重い中核処理は**モック**で代替しつつ、後から本物へ差し替えられるように設計されています。

## 技術スタックと前提

- **プラットフォーム**: Android。
- **UIフレームワーク**: Jetpack Compose。
- **パッケージ**: `ai.pianisticism`。
- **想定端末**: Pixel 10。
- **画面回転で壊れない**: 回転などの構成変更でUI状態が失われないよう、**状態は ViewModel + StateFlow に保持**します。Compose の再生成（recomposition）や Activity 再生成をまたいでも、レッスンの進行状態が維持されます。

## アプリ構造

- **MVVM** アーキテクチャを採用します。UI（Compose）は ViewModel を観測し、ViewModel が状態とロジックを保持します。
- 画面遷移は **Navigation Compose** で管理します（初期設定・計画・日々の練習・レッスンなどの画面間遷移）。
- 音声対話は**アプリ内で完結**します。先生の発話と生徒の音声入力をまとめて **`VoiceSession`** インターフェースの裏に隠し、レッスンが音声中心のマルチモーダル対話になるための土台とします（詳細は後述）。

## モック層 — インターフェースの裏側

中核処理（現状観測・評価）は、3つのインターフェースの裏に隠されています。これらを **`DiagnosisEngine`** が合成し、1本の診断パイプラインとして UI／ViewModel へ提供します。対話生成の `AiCoach` も同じく差し替え可能なモックです。

- **`MusicPerformanceInputSource`**: 音楽（ピアノ演奏）の入力源。**現在の想定では入力は MIDI ではなく、マイクでピアノ演奏を聴くだけ**。実機では `AudioRecord` でマイク音声を取り込み、オンセット／ピッチ解析にかける。プロトタイプではランダムな合成キャプチャを生成。
- **`FeatureExtractor`**: 演奏から特徴量を抽出し、`PerformanceFeatures` を生成。タイミング・ベロシティ・左右バランス・ペダルなどを数値化する想定。プロトタイプではランダム生成。
- **`Evaluator`**: 特徴量を評価し、`ImprovementRequestTarget`（改善要求点）やスコアを返す。崩れ・音楽性・工夫の余地の3カテゴリ（`ImprovementCategory`）でどの観点がどの程度かを分類する想定。プロトタイプではランダム生成。詳細は[指摘観点カタログ](./improvement-requests.md)。
- **`AiCoach`**: 診断結果と文脈から、先生の対話・指示を生成。実機ではLLM等を呼ぶ想定。プロトタイプでは人格別テンプレートで生成。

```mermaid
flowchart TD
    UI[Compose UI / ViewModel] --> DE[DiagnosisEngine]
    DE --> MS["PerformanceListener（モック: マイク演奏）"]
    DE --> FE["FeatureExtractor（モック: 特徴量）"]
    DE --> EV["Evaluator（モック: 改善要求点・スコア）"]
    UI --> AC["AiCoach（モック: 対話生成）"]
    UI --> VS["VoiceSession（音声入出力の境界）"]
    UI --> REPO["SessionRepository（レッスン記録）"]
```

## 音声の境界 — `VoiceSession`

マルチモーダルAIとの音声対話は **`VoiceSession`** という1つのインターフェースに隠しています。

- **プロトタイプ（`MockVoiceSession`）**: 先生の発話は Android `TextToSpeech`、生徒の音声は `SpeechRecognizer`。いずれもアプリ内で完結（システムの認識ダイアログは使わない）。`RECORD_AUDIO` をランタイム要求し、認識途中の文字列を「聞き取り中…」としてライブ表示。
- **本番（`GeminiLiveVoiceSession`）**: Gemini Live API（WSS）に丸ごと差し替え。マイクの生PCM（16-bit / 16kHz / mono）を送り、返ってくる音声（24kHz PCM）を再生する **speech-to-speech**。STT/TTS 部品は不要になり、VAD・割り込み（barge-in）・ターン管理・文字起こしはサーバ側が担う。

`LessonViewModel` は「話す／聴く」と認識結果だけを見ればよく、ローカル合成か Gemini Live かを意識しません。

## 差し替え可能性

この構成の要点は、**外から見えるインターフェースは本番もモックも同じ**だという点です。`MusicPerformanceInputSource` / `FeatureExtractor` / `Evaluator` / `AiCoach` / `VoiceSession` は、それぞれ独立に実物へ置き換えられます。たとえば:

- `FeatureExtractor` だけを実際のマイク音響解析に差し替える。
- `VoiceSession` を `GeminiLiveVoiceSession` に差し替えて音声対話を本番化する。
- 残りはモックのまま、段階的に本物化していく。

UI・ViewModel・`DiagnosisEngine` の合成ロジックには手を入れずに済むため、体験を壊さずに中身を育てられます。

## レッスン記録

レッスンの内容・コメント・重点練習箇所などは、**`SessionRepository`** を通じて記録されます。これらは次回レッスンの文脈や計画更新の材料となり、反復学習ループを支えるデータになります。
