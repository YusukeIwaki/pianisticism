package ai.pianisticism.mock

import ai.pianisticism.domain.Piece
import ai.pianisticism.domain.Section
import ai.pianisticism.domain.TechniqueKind
import ai.pianisticism.domain.TechnicalElement

/**
 * IMSLP から取得・分析した想定の楽曲ライブラリ（モック）。
 * 本物では取得 → テクニカル要素抽出の分析パイプラインがここを埋める。
 */
object MockLibrary {

    val pieces: List<Piece> = listOf(
        Piece(
            id = "burgmuller_arabesque",
            title = "アラベスク",
            composer = "ブルクミュラー",
            difficulty = 2,
            totalMeasures = 38,
            approxDurationSec = 60,
            analyzed = true,
            sections = listOf(
                Section(
                    0, "A部 (1–8小節)", 1..8, hasRepeat = true,
                    techniques = listOf(
                        TechnicalElement(TechniqueKind.SCALE_RUN, "1–4小節", "右手の速い下行音階。粒を揃える。"),
                        TechnicalElement(TechniqueKind.RHYTHM, "全体", "左手のリズムを走らせない。"),
                    ),
                ),
                Section(
                    1, "B部 (9–22小節)", 9..22, hasRepeat = false,
                    techniques = listOf(
                        TechnicalElement(TechniqueKind.DYNAMICS, "9–16小節", "クレッシェンドの作り込み。"),
                        TechnicalElement(TechniqueKind.LEAP, "17–20小節", "左手の跳躍。"),
                    ),
                ),
                Section(
                    2, "A'部 (23–38小節)", 23..38, hasRepeat = true,
                    techniques = listOf(
                        TechnicalElement(TechniqueKind.SCALE_RUN, "23–26小節", "再現部の音階。終止に向けた収束。"),
                    ),
                ),
            ),
        ),
        Piece(
            id = "beethoven_fur_elise",
            title = "エリーゼのために",
            composer = "ベートーヴェン",
            difficulty = 3,
            totalMeasures = 100,
            approxDurationSec = 175,
            analyzed = true,
            sections = listOf(
                Section(
                    0, "主題A (1–22小節)", 1..22, hasRepeat = true,
                    techniques = listOf(
                        TechnicalElement(TechniqueKind.ORNAMENT, "1–4小節", "有名な半音の動き。脱力して粒を揃える。"),
                        TechnicalElement(TechniqueKind.PEDAL, "全体", "和声ごとのペダル踏み替え。"),
                    ),
                ),
                Section(
                    1, "B部 (23–38小節)", 23..38, hasRepeat = false,
                    techniques = listOf(
                        TechnicalElement(TechniqueKind.CHORDS, "23–30小節", "右手の和音と歌わせ。"),
                        TechnicalElement(TechniqueKind.DYNAMICS, "31–38小節", "盛り上がりの設計。"),
                    ),
                ),
                Section(
                    2, "C部 (60–82小節)", 60..82, hasRepeat = false,
                    techniques = listOf(
                        TechnicalElement(TechniqueKind.SCALE_RUN, "60–66小節", "速い分散和音と半音階。"),
                        TechnicalElement(TechniqueKind.HAND_CROSS, "76–82小節", "左右のバランスと低音の保持。"),
                    ),
                ),
            ),
        ),
        Piece(
            id = "chopin_nocturne_9_2",
            title = "ノクターン Op.9-2",
            composer = "ショパン",
            difficulty = 5,
            totalMeasures = 34,
            approxDurationSec = 270,
            analyzed = true,
            sections = listOf(
                Section(
                    0, "主題 (1–8小節)", 1..8, hasRepeat = true,
                    techniques = listOf(
                        TechnicalElement(TechniqueKind.POLYPHONY, "全体", "右手の旋律を左手伴奏より浮かせる。"),
                        TechnicalElement(TechniqueKind.PEDAL, "全体", "豊かに、しかし濁らせないペダル。"),
                    ),
                ),
                Section(
                    1, "装飾の展開 (9–16小節)", 9..16, hasRepeat = false,
                    techniques = listOf(
                        TechnicalElement(TechniqueKind.ORNAMENT, "11–14小節", "即興的な装飾音符の自由なテンポ。"),
                        TechnicalElement(TechniqueKind.RHYTHM, "全体", "ルバートの中でも左手は安定。"),
                    ),
                ),
                Section(
                    2, "コーダ (25–34小節)", 25..34, hasRepeat = false,
                    techniques = listOf(
                        TechnicalElement(TechniqueKind.SCALE_RUN, "26–30小節", "速いカデンツァ風パッセージ。"),
                        TechnicalElement(TechniqueKind.DYNAMICS, "31–34小節", "消えゆく終止。"),
                    ),
                ),
            ),
        ),
        Piece(
            id = "bach_minuet_g",
            title = "メヌエット ト長調 BWV Anh.114",
            composer = "J.S.バッハ (ペツォールト)",
            difficulty = 1,
            totalMeasures = 32,
            approxDurationSec = 90,
            analyzed = true,
            sections = listOf(
                Section(
                    0, "前半 (1–16小節)", 1..16, hasRepeat = true,
                    techniques = listOf(
                        TechnicalElement(TechniqueKind.POLYPHONY, "全体", "右手と左手を独立した声部として。"),
                        TechnicalElement(TechniqueKind.RHYTHM, "全体", "3拍子の流れを保つ。"),
                    ),
                ),
                Section(
                    1, "後半 (17–32小節)", 17..32, hasRepeat = true,
                    techniques = listOf(
                        TechnicalElement(TechniqueKind.ORNAMENT, "17–24小節", "トリルの入れ方。"),
                        TechnicalElement(TechniqueKind.LEAP, "25–32小節", "左手の音域移動。"),
                    ),
                ),
            ),
        ),
    )

    fun byId(id: String): Piece? = pieces.firstOrNull { it.id == id }
}
