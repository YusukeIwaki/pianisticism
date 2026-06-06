# プロダクトの狙い・勝ち筋（原典: ABSTRACT.md）

ChatGPT との初期ディスカッションの要約。既存アプリとの差別化、MVP案、プラットフォームの当初見解。

## 結論

既存アプリは強いが、多くは「正しい音・タイミングを検出して教材/曲を進める」方向。**「講師がその場で聴いて、崩れやすい癖から熟練度・練習方針を判断する」**領域には差別化の余地がある。

作る価値はあるが、**初心者向け教材アプリとして作ると厳しい**。勝ち筋は、既存アプリが苦手な「**講師の耳**」をプロダクト化すること。

狙うポジション:

> マイク/音声/映像から、演奏の崩れ方をリアルタイム診断し、先生のように練習方法まで会話で返す AIピアノコーチ

## 既存プレイヤー（ABSTRACT 時点の要約）

| 製品 | ざっくり特徴 | 強い | 弱そう |
|---|---|---|---|
| Simply Piano | マイクで演奏を聴きリアルタイムFB。任意のピアノ対応 | 初心者UX・教材導線・認知度 | 「弾けた/弾けてない」の教材進行型。講師的診断の深さに余地 |
| flowkey | 曲ベース学習・Wait Mode・即時FB | 曲数・導入のしやすさ | 指導が受動的。個別診断より「曲を弾けるように」寄り |
| Skoove | 初〜上級・演奏を聴いてリアルタイムFB | 読譜・基礎・練習ステップ構成 | AI講師というよりインタラクティブ教材寄り |
| Yousician | 楽器横断の学習アプリ | 楽器横断・ゲーミフィケーション | ピアノ特化の講師品質で差別化余地 |
| Piano Marvel | 読譜評価 SASR を強く打ち出す | 読譜・練習量・教育機関寄り | 現代的AIコーチ感に余地 |

## 差別化の軸

既存が見がちな軸:「正しい音か」「タイミングが合うか」「曲を最後まで進めたか」。

優位を作れる軸（＝講師の診断ロジック）:
- 譜読みで止まっているのか、リズム内在化で崩れているのか
- 右手が急ぐ／左手伴奏で拍が沈む／跳躍前にテンポが揺れる
- 16分音符の粒が前のめり／付点が三連寄り
- ペダルが濁る／離鍵が遅い／フレーズ終端で脱力できていない
- 今やるべきは通し練習でなく2小節ループ・片手・変奏リズム・メトロノーム裏拍

ポイント: **LLM に演奏判定を丸投げしない**。音価・拍・ズレ・ベロシティ・ペダル・テンポ揺れはローカル/サーバの決定的解析で数値化し、その結果を LLM に渡して「講師らしい言語化・練習提案」をさせる。

## MVP案（ABSTRACT 時点）

最初の MVP は **MIDIキーボード前提**を提案していた（マイク採音だけで和音/ペダル/弱音/残響/環境音を安定判定するのは難しく、既存大手も強い領域のため）。

> ※ ただし**現行プロジェクトの想定入力はマイクのみ**（`MusicPerformanceInputSource`）に変更されている。

おすすめMVP:「**30秒弾く → AI講師が熟練度・崩れポイント・今日の練習メニューを返す**」。対象は初心者より「少し弾ける人」（ブルグミュラー、ソナチネ、J-POP伴奏、ジャズ初級、保育士試験、合唱伴奏、趣味再開組）。

機能を絞る:
1. 入力で演奏を録る
2. クリック/基準テンポあり・なしの両方で解析
3. 拍ズレ・音価・和音の同時性・左右バランス・テンポ揺れ・ミス後の復帰力をスコア化
4. 「弾けていない」でなく「崩れる原因はここ」と説明
5. 2〜3分の練習メニューをその場で生成
6. もう一度弾かせて改善を比較

## iOS / Android の当初見解

ABSTRACT では **iOS（iPad/iPhone）先行**を推奨していた。理由: 日本のモバイルOSシェアが iOS 優位／音楽アプリはデバイス差が品質に直結し iOS の方がばらつきが小さい／Core MIDI・AVAudioEngine が扱いやすい。ただし「Android に強く、Gemini Live 連携を売りにした技術プロトタイプなら Android 先行もあり」とも。

> ※ **本プロジェクトは Android で実装**している。

## 参考URL（原典の引用）

1. Simply Piano — https://www.joytunes.com/simply-piano
2. flowkey — https://www.flowkey.com/en
3. Skoove — https://www.skoove.com/ja
4. Yousician — https://yousician.com/
5. Piano Marvel — https://pianomarvel.com/
6. Simply careers（音響認識/Deep Learning 訴求）— https://www.hellosimply.com/careers
7. Gemini Live API — https://ai.google.dev/gemini-api/docs/live-api
8. StatCounter（日本モバイルOSシェア）— https://gs.statcounter.com/os-market-share/mobile/japan
9. Apple Core MIDI — https://developer.apple.com/documentation/coremidi/
10. Android Oboe 低レイテンシ音声 — https://developer.android.com/games/sdk/oboe/low-latency-audio
