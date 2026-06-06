# 競合状況とサマリー（原典: deep-research-report.md ①）

## エグゼクティブサマリー

現在のピアノ学習プロダクトは大きく4系統:

1. **消費者向け学習アプリ**（マイク/MIDIで弾いた内容を即時判定）: Yousician・Simply Piano・Skoove・flowkey
2. **実践ツール**（譜読み・練習支援・進捗可視化が強い）: Piano Marvel・Synthesia
3. **メーカー製コンパニオンアプリ**（自社ピアノと深く連動）: Yamaha Smart Pianist・CASIO MUSIC SPACE
4. **MR/空間UI 系**: PianoVision

多くの製品が前面に出すのは「音高正誤・タイミング・曲ライブラリ・伴奏・分割練習・譜読み支援」。一方で、**「どこで壊れたか」を教師の言葉で診断する細粒度の失敗分類／音色・打鍵質・声部バランスの説明可能な評価／姿勢・手型と音の崩れを結ぶコーチング**は、まだ前面化されていない。ここが差別化の余地。

技術構成の核心: **リアルタイム評価の中核はローカル、会話コーチはクラウド**というハイブリッド。音価・拍内位置・ベロシティ・ペダル・簡易姿勢は端末で判定し、クラウド（例: Gemini Live）は「理由説明・次の練習指示・振り返り会話」に使う。

事業: 当初は **iOSファースト**が妥当との結論（日本の iOS シェア優位・ハード多様性が小さく検証コスト低）。品質が固まってから Android 展開という二段構え。（※本プロジェクトは Android 実装）

結論: 作るべきは「単に正誤判定するアプリ」ではなく、**壊れ方を教師語彙で説明し直し方まで提示する“故障点ベースのリアルタイム練習OS”**。MVP は MIDIファースト/マイクフォールバック・片手分離練習・タイミング/ダイナミクス診断・短い音声コーチ・セッションごとの改善課題の自動生成に絞る。姿勢推定や高度な音色評価、先生向けダッシュボードは第二段階。

> ※「故障点」は現行では **改善要求点（崩れ/音楽性/工夫）** に再整理（`docs/docs/improvement-requests.md`）。

## 既存プロダクト比較（公開情報ベース。ms値は多くが未公開）

| 製品 | 会社 | プラットフォーム | リアルタイム性 | モダリティ | 主な機能 | 価格 | 主対象 | 強み | 弱み |
|---|---|---|---|---|---|---|---|---|---|
| Piano by Yousician | Yousician | PC/Mac/iOS/Android | instant feedback（具体ms未公開） | 音声（MIDIは前面訴求弱） | 精度・タイミング判定、段階別カリキュラム、理論、視奏 | Personal 月$9.99〜 | 初〜上級・自習・教師補助 | クロスプラットフォーム汎用性 | 姿勢/映像評価・打鍵質説明は弱い |
| Simply Piano | Simply | iPhone/iPad/Android/Apple Vision | immediately recognize（ms未公開） | 音声+MIDI | 曲ライブラリ、コース、進捗、5分ワークアウト | 例: 個人$33.49、年$129.99〜 | 初心者・家族・一般 | UXが分かりやすい・大衆訴求 | 段階学習中心、教師的失敗分類は薄い |
| flowkey | flowkey | iOS/iPadOS/Web中心 | instantly tells you（ms未公開） | 音声（MIDI明示不足） | 曲を見ながら練習、Premium/Family | 無料枠＋Premium（地域差） | 初〜中級 | 曲学習の入りやすさ | 姿勢・高度評価訴求弱、価格地域差 |
| Skoove | Learnfield | Apple/Android（Web前提） | real-time feedback（ms未公開） | USB/BT MIDI・マイク | 理論・譜読み・テクニック・500+レッスン・ループ/テンポ | 地域依存（JP例 ¥550〜¥14,800 IAP） | 初〜上級・アコースティック可 | マイクもMIDIも扱える | 姿勢/説明可能な音色評価は不明 |
| Playground | Playground Sessions | Win/Mac/iPhone/iPad/Android | リアルタイムFB（マイク版Beta、MIDIが高精度） | マイク+MIDI/ケーブル | Bootcamp、2,000+曲、time stretching、loop | 月$24.99/年$149.99/Lifetime$349.99 | 初〜上級・家族・独学 | 構造化カリキュラム・デスクトップ | マイク判定は新機能でMIDI依存度高 |
| Piano Marvel | Piano Marvel | iOS/Android/Win/Mac/Chromebook | リアルタイムFB、SASR適応型視奏評価 | MIDI中心 | 25,000+曲/練習、視奏評価SASR、動画レッスン | 3か月$49.99〜年$129.99 | 譜読み強化・教室・真面目層 | 視奏評価と進捗測定が突出 | AI会話コーチ・姿勢評価は主戦場でない |
| Synthesia | Synthesia | Win/macOS/Android/iPad | Immediate feedback、正しい音まで待つ | MIDI/MusicXML/lighted keyboard | 落下ノート、譜面、左右分離、進捗 | 買い切り$39（セール$29） | 自習・教室・軽量支援 | シンプル・低価格・買い切り | 教師的説明や高度AIは薄い |
| Melodics for iPad | Melodics | iPad | real-time/instant feedback | ピアノはMIDI中心 | 2,000+レッスン、500+曲、スコア・レベル | 月¥3,500/年¥22,000 | 鍵盤・ビート・プロデューサー寄り | リズム/グルーヴ訓練 | クラシック教授学・姿勢診断より鍵盤スキル色 |
| PianoVision | PianoVision | Meta Quest | MR視覚誘導・performance stats・low latency | MIDI/hand tracking/仮想鍵盤/MR | MRガイド、AI teacher "Ludwig"、統計、10,000+曲(Plus) | Basic買い切り$9.99、Plusはサブスク | MR好き・初〜中級・新UI志向 | 鍵盤上UIと身体性の統合が新しい | ヘッドセット前提・長時間摩擦・別市場 |
| Smart Pianist | Yamaha | iOS/Android | Audio To Score はファイル解析寄り（即時挙動未公開） | 端末音声ファイル+互換Yamahaピアノ | Audio To Score、自動伴奏、PDFから参照演奏、パートOFF | 無料 | Yamahaデジタルピアノ所有者 | ハード連携・伴奏/スコア生成 | 汎用AI講師でなくメーカー機能拡張 |
| CASIO MUSIC SPACE | Casio | スマートデバイス | 練習支援あり、採点/遅延は未公開 | 楽器接続・PDF・音源再生 | Score Viewer、PDF、Advisor、Live Concert Simulator | 公開ソースで価格不明 | Casio対応機種ユーザー | ハード連携・練習補助 | AI診断・マルチモーダル評価の訴求限定的 |

**パターン**: 消費者向け主力は「音高正誤＋タイミング＋継続UX」に寄り、メーカー製は「自社ハードを便利にする」色が強い。逆に「休符後の出遅れ／左手伴奏の崩壊／メロディ埋没／跳躍前のためらい／打鍵が浅く音価が痩せる／脱力できず連打が詰まる」といった**教師が実際に見ている故障点単位の説明可能評価**は勝ち筋になり得る。
