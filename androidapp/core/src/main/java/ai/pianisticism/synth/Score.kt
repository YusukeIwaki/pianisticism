package ai.pianisticism.synth

/** どちらの手のパートか（合成時のレジスタ/音量の既定に使う）。 */
enum class Hand { LEFT, RIGHT }

/** 楽譜上の 1 音。 */
data class ScoreNote(
    val midi: Int,
    val startBeat: Float,
    val durBeats: Float,
    val hand: Hand,
)

/** データセット生成・テストに使う小さな楽譜。 */
data class SynthScore(
    val name: String,
    val tempoBpm: Float,
    val notes: List<ScoreNote>,
) {
    val lengthBeats: Float = notes.maxOfOrNull { it.startBeat + it.durBeats } ?: 0f
}

/**
 * 学習・評価用の楽譜カタログ。実曲の代わりに、各観点の「起きる場面」
 * （休符・跳躍・連打・和声切替・両手のバランス）を必ず含む小品を機械生成する。
 */
object ScoreLibrary {

    /**
     * バリエーション番号（0..2）で旋律が少し変わる 4 小節のエチュード。
     * 3 小節目の頭 2 拍は両手とも休む全休（フレーズ境界）。マイク 1 本のモノラル解析では
     * どちらかの手が鳴り続けていると「休符」が観測できないため、休符は総休符にしている。
     */
    fun etude(variation: Int = 0, tempoBpm: Float = 96f): SynthScore {
        val notes = mutableListOf<ScoreNote>()

        // ---- 左手: 八分のアルベルティ伴奏。3 小節目の頭 2 拍（全休）は休む ----
        val lhPatterns = listOf(
            intArrayOf(48, 55, 52, 55), // C3 G3 E3 G3
            intArrayOf(45, 52, 48, 52), // A2 E3 C3 E3
            intArrayOf(43, 50, 47, 50), // G2 D3 B2 D3
            intArrayOf(48, 55, 52, 55),
        )
        for (bar in 0 until 4) {
            val pat = lhPatterns[bar]
            for (eighth in 0 until 8) {
                val beat = bar * 4f + eighth * 0.5f
                if (beat >= 8f && beat < 10f) continue // 全休
                notes += ScoreNote(pat[eighth % 4], beat, 0.5f, Hand.LEFT)
            }
        }

        // ---- 右手: 跳躍を含むフレーズ → 全休 → 静かな再開 → 八分の連打句 ----
        val melodyBase = when (variation % 3) {
            // 5 音目（beat 4）はオクターブ跳躍（休符と独立な「跳躍の場面」）
            0 -> intArrayOf(72, 74, 76, 77, 88, 79, 76, 74)
            1 -> intArrayOf(76, 77, 79, 81, 91, 81, 79, 77)
            else -> intArrayOf(72, 76, 74, 77, 89, 79, 77, 76)
        }
        // 1-2 小節: 8 音の歌うフレーズ（四分）
        melodyBase.forEachIndexed { i, m ->
            notes += ScoreNote(m, i * 1f, 1f, Hand.RIGHT)
        }
        // 3 小節: 頭 2 拍は全休 → 直前と近い音で再開（跳躍と混同させない）
        val reentry = melodyBase[7]
        notes += ScoreNote(reentry + 2, 10f, 1f, Hand.RIGHT)
        notes += ScoreNote(reentry, 11f, 1f, Hand.RIGHT)
        // 4 小節: 八分音符の同音連打を含む走句
        val runBase = melodyBase[2]
        val run = intArrayOf(runBase, runBase, runBase, runBase + 1, runBase + 3, runBase + 1, runBase, runBase - 2)
        run.forEachIndexed { i, m ->
            notes += ScoreNote(m, 12f + i * 0.5f, 0.5f, Hand.RIGHT)
        }

        return SynthScore("etude-v${variation % 3}", tempoBpm, notes.sortedBy { it.startBeat })
    }
}
