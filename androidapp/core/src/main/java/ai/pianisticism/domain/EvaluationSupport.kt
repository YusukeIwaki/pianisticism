package ai.pianisticism.domain

/**
 * 「観点ごとの degree」から [Evaluation] を組み立てる共通ロジック。
 * モック評価器（mock/MockEvaluator）と学習済み評価器（analysis/TrainedEvaluator）で
 * 同じゲーティング（曲が持つテクニカル要素との整合）・選抜・スコア化を共有する。
 */
object EvaluationComposer {

    /** 観点として提示する degree の下限。 */
    const val DEGREE_FLOOR = 0.25f

    /** 一度に指摘する観点の上限（言われすぎ防止）。 */
    const val MAX_TARGETS = 3

    fun compose(
        features: PerformanceFeatures,
        context: PracticeContext,
        degrees: Map<ImprovementRequestType, Float>,
    ): Evaluation {
        val piece = context.piece
        val techniques = piece?.sections?.flatMap { it.techniques }?.map { it.kind }?.toSet() ?: emptySet()

        val targets = degrees.entries
            .filter { (type, _) -> isRelevant(type, techniques) }
            .filter { it.value >= DEGREE_FLOOR }
            .sortedByDescending { it.value }
            .take(MAX_TARGETS)
            .map { (type, degree) ->
                ImprovementRequestTarget(type, degree.coerceIn(0f, 1f), measureHintFor(type, piece))
            }

        val penalty = targets.sumOf { (it.degree * weightOf(it.type.category)).toDouble() }.toInt()
        val score = (100 - penalty).coerceIn(0, 100)
        return Evaluation(score, features, targets)
    }

    /** 曲にその要素が無い観点は指摘しない（例: ペダル課題の無い曲でペダル濁りを言わない）。 */
    fun isRelevant(type: ImprovementRequestType, techniques: Set<TechniqueKind>): Boolean = when (type) {
        ImprovementRequestType.HESITATE_BEFORE_LEAP ->
            TechniqueKind.LEAP in techniques || TechniqueKind.HAND_CROSS in techniques
        ImprovementRequestType.MUDDY_PEDAL -> TechniqueKind.PEDAL in techniques
        ImprovementRequestType.MELODY_BURIED ->
            TechniqueKind.POLYPHONY in techniques || TechniqueKind.DYNAMICS in techniques
        ImprovementRequestType.FLAT_DYNAMICS -> TechniqueKind.DYNAMICS in techniques
        else -> true
    }

    fun weightOf(category: ImprovementCategory): Float = when (category) {
        ImprovementCategory.TECHNICAL -> 22f
        ImprovementCategory.MUSICALITY -> 14f
        ImprovementCategory.REFINEMENT -> 8f
    }

    /** 観点に対応する曲中の箇所（セクション/小節ヒント）。 */
    fun measureHintFor(type: ImprovementRequestType, piece: Piece?): String {
        if (piece == null) return ""
        val kind = when (type) {
            ImprovementRequestType.MUDDY_PEDAL -> TechniqueKind.PEDAL
            ImprovementRequestType.HESITATE_BEFORE_LEAP -> TechniqueKind.LEAP
            ImprovementRequestType.MELODY_BURIED -> TechniqueKind.POLYPHONY
            ImprovementRequestType.FLAT_DYNAMICS, ImprovementRequestType.ROOM_FOR_EXPRESSION -> TechniqueKind.DYNAMICS
            ImprovementRequestType.TENSE_REPEAT -> TechniqueKind.SCALE_RUN
            else -> null
        }
        val match = piece.sections.flatMap { sec -> sec.techniques.map { sec to it } }
            .firstOrNull { kind != null && it.second.kind == kind }
        return match?.let { "${it.first.label} / ${it.second.measureHint}" }
            ?: piece.sections.firstOrNull()?.label.orEmpty()
    }
}
