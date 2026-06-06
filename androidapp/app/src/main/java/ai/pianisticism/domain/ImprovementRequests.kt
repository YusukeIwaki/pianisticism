package ai.pianisticism.domain

/**
 * 教師が見る観点の大分類。
 * 「故障(壊れ)」だけでなく、音楽性や工夫の余地まで含めるための分割。
 */
enum class ImprovementCategory(val label: String) {
    /** 崩れ＝客観的な乱れ。直すべきもの。 */
    TECHNICAL("崩れ（技術的な乱れ）"),

    /** 音楽性・表現。旋律の歌わせ方・強弱・フレーズの自然さ。より良くするもの。 */
    MUSICALITY("音楽性・表現"),

    /** 工夫の余地。音は取れているが「もっと良い弾き方がある」という提案。 */
    REFINEMENT("工夫の余地"),
}

/**
 * 教師がレッスンで注目しコメントする観点（崩れ・音楽性・工夫の余地）。
 * deep-research-report.md の故障点カタログを、音楽性・工夫の観点まで広げたもの。
 * プロトタイプでは [Evaluator] が、各指標に整合する形で生成する。
 */
enum class ImprovementRequestType(
    val category: ImprovementCategory,
    val displayName: String,
    /** 機械で取る指標（モックで数値化する対象）。 */
    val metric: String,
    /** 生徒に返すコメント。崩れは「直す」、音楽性/工夫は「より良く」の語り口。 */
    val feedback: String,
) {
    /* ---- 崩れ（TECHNICAL） ---- */
    LATE_AFTER_REST(
        ImprovementCategory.TECHNICAL,
        "休符のあとで出遅れる",
        "無音区間後の初発音遅延・再開時の拍ずれ",
        "休符後の入りが遅れています。『入る前の準備』だけを取り出して練習しましょう。",
    ),
    LEFT_HAND_RUSH(
        ImprovementCategory.TECHNICAL,
        "左手伴奏が走る",
        "左手の拍内オンセット誤差・拍ごとのばらつき",
        "左手が走っています。右手を止めて、左手だけメトロノームで合わせましょう。",
    ),
    TENSE_REPEAT(
        ImprovementCategory.TECHNICAL,
        "手の力みで連打が詰まる",
        "打鍵間隔のばらつき・過大ベロシティ",
        "力みで連打が詰まっています。脱力して打鍵の高さを減らしましょう。",
    ),
    MUDDY_PEDAL(
        ImprovementCategory.TECHNICAL,
        "ペダルで濁る",
        "ペダル重なり・和声切り替わり時の解放遅延",
        "和声が変わってもペダルが濁っています。ここは『先に離す』を意識しましょう。",
    ),
    HESITATE_BEFORE_LEAP(
        ImprovementCategory.TECHNICAL,
        "跳躍前で止まる",
        "跳躍前の待ち時間・前音の長すぎ",
        "跳躍の前に迷いが出ています。移動先を先に見る練習に切り替えましょう。",
    ),

    /* ---- 音楽性・表現（MUSICALITY） ---- */
    MELODY_BURIED(
        ImprovementCategory.MUSICALITY,
        "主旋律が伴奏に埋もれる",
        "右手/左手のベロシティ比（声部バランス）",
        "主旋律が伴奏に埋もれています。右手をもっと『歌う音量』にして旋律を浮かせましょう。",
    ),
    FLAT_DYNAMICS(
        ImprovementCategory.MUSICALITY,
        "強弱の起伏が乏しい",
        "区間内の強弱レンジ（ダイナミクスの幅）",
        "全体が一本調子です。f と p の差をはっきり付けて、表情を作りましょう。",
    ),
    UNNATURAL_PHRASING(
        ImprovementCategory.MUSICALITY,
        "旋律が不自然・機械的",
        "フレーズ内の抑揚・終端処理の自然さ",
        "音は合っていますが、旋律が少し機械的です。フレーズの山と収めを意識して歌いましょう。",
    ),

    /* ---- 工夫の余地（REFINEMENT） ---- */
    ROOM_FOR_EXPRESSION(
        ImprovementCategory.REFINEMENT,
        "より良い表現の余地",
        "解釈・歌い回しの伸びしろ",
        "悪くありません。ただ、ここはもっと良い弾き方があります。少しテンポを揺らして歌ってみましょう。",
    ),
}

/**
 * 1回の演奏から抽出した特徴量（プロトタイプではモック）。
 * 崩れ系の指標に加え、音楽性（強弱レンジ・フレーズの自然さ）も持つ。
 */
data class PerformanceFeatures(
    val onsetErrorMs: Float,        // 拍内オンセット誤差の平均（+ は遅れ）
    val tempoDriftPct: Float,       // テンポの揺れ（基準比 %）
    val lrBalanceDb: Float,         // 右手 - 左手 の音量差（dB。低いと旋律が埋もれ気味）
    val restRecoveryMs: Float,      // 休符後の再開遅延
    val pedalOverlapMs: Float,      // 和声切替時のペダル重なり
    val ioiVarianceMs: Float,       // 打鍵間隔のばらつき
    val velocityMean: Float,        // 平均ベロシティ 0..127
    val leapHesitationMs: Float,    // 跳躍前の待ち時間
    val dynamicRangeDb: Float,      // 区間内の強弱レンジ（大きいほど表情豊か）
    val phrasingNaturalness: Float, // フレーズの自然さ 0..1（高いほど自然に歌えている）
) {
    companion object {
        /** だいたい良い演奏の基準値（比較用）。 */
        val IDEAL = PerformanceFeatures(
            onsetErrorMs = 10f,
            tempoDriftPct = 2f,
            lrBalanceDb = 6f,
            restRecoveryMs = 30f,
            pedalOverlapMs = 20f,
            ioiVarianceMs = 12f,
            velocityMean = 72f,
            leapHesitationMs = 40f,
            dynamicRangeDb = 18f,
            phrasingNaturalness = 0.9f,
        )
    }
}

/** 観点1件の診断結果。degree は 0..1（崩れの深刻度／音楽性の不足度／工夫の伸びしろ）。 */
data class ImprovementRequestTarget(
    val type: ImprovementRequestType,
    val degree: Float,
    val measureHint: String,
)

/** 1回の演奏に対する評価結果。 */
data class Evaluation(
    /** 総合スコア 0..100。スコアカードではなく目安。 */
    val score: Int,
    val features: PerformanceFeatures,
    val targets: List<ImprovementRequestTarget>,
) {
    /** 最も目立つ観点（カテゴリ問わず）。 */
    val topTarget: ImprovementRequestTarget? get() = targets.maxByOrNull { it.degree }

    /** 最も深刻な「崩れ」。達成判定に使う。 */
    val topTechnical: ImprovementRequestTarget?
        get() = targets.filter { it.type.category == ImprovementCategory.TECHNICAL }
            .maxByOrNull { it.degree }

    /** 演奏中に止めて指摘しうる観点（工夫の余地は弾き終えた後のコメント扱い）。 */
    val interruptible: ImprovementRequestTarget?
        get() = targets.filter { it.type.category != ImprovementCategory.REFINEMENT }
            .maxByOrNull { it.degree }
}
