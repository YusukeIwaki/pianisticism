package ai.pianisticism.domain

/**
 * レッスン進行の純粋なルール。UI/時間に依存しないのでユニットテストしやすい。
 */
object LessonRules {

    /** 練習している様子が無いまま終了確認を出すまでの秒数（仕様: 3分）。 */
    const val INACTIVITY_LIMIT_SEC = 180

    /** 課題達成とみなす総合スコアのしきい値。 */
    const val ACHIEVE_SCORE = 70

    /** この程度を超える「崩れ」があれば達成扱いにしない（音楽性・工夫の余地は妨げない）。 */
    const val ACHIEVE_TECHNICAL_CEILING = 0.5f

    /**
     * 練習中に演奏を止めて指摘すべきか。
     * 先生の指摘積極性と観点の程度の積で判定する。
     */
    fun shouldInterrupt(style: TeacherStyle, target: ImprovementRequestTarget): Boolean =
        target.degree * style.interruptEagerness >= 0.30f

    /**
     * 指摘を無視されたときの機嫌の変化量（負）。
     * 無視が連続するほど、また怒りやすい先生ほど大きく下がる。
     */
    fun moodDeltaOnIgnore(style: TeacherStyle, consecutiveIgnores: Int): Float =
        -(0.12f + 0.06f * (consecutiveIgnores - 1).coerceAtLeast(0)) * (0.5f + style.angerSensitivity)

    /** 生徒が指摘に素直に応じたときの機嫌回復。 */
    fun moodDeltaOnComply(): Float = 0.1f

    /** 課題が達成されたか。崩れ（TECHNICAL）が残っていなければ、音楽性の伸びしろは許容する。 */
    fun isAchieved(evaluation: Evaluation): Boolean =
        evaluation.score >= ACHIEVE_SCORE &&
            (evaluation.topTechnical?.degree ?: 0f) < ACHIEVE_TECHNICAL_CEILING

    /** 無活動が制限を超えたか。 */
    fun isInactive(secondsSinceActivity: Int): Boolean =
        secondsSinceActivity >= INACTIVITY_LIMIT_SEC
}
