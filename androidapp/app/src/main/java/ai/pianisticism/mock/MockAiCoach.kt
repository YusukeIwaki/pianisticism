package ai.pianisticism.mock

import ai.pianisticism.domain.AiCoach
import ai.pianisticism.domain.CoachInput
import ai.pianisticism.domain.CoachTurn
import ai.pianisticism.domain.LessonRules
import ai.pianisticism.domain.MessageKind
import ai.pianisticism.domain.ImprovementCategory
import ai.pianisticism.domain.TeacherStyle
import kotlin.random.Random

/**
 * モックの対話生成。実際はマルチモーダルAI（例: Gemini Live）が担う部分を、
 * 先生の人格ごとの言い回しテンプレートで近似する。
 */
class MockAiCoach(private val rng: Random = Random.Default) : AiCoach {

    override fun reply(style: TeacherStyle, input: CoachInput): CoachTurn = when (input) {
        is CoachInput.Greeting -> greeting(style, input)
        is CoachInput.JournalReference -> journalReference(style, input)
        is CoachInput.GapNarration -> CoachTurn(
            text = input.gap.summary + " " + tail(style),
            suggestedReplies = listOf("メニューを見せて", "今日はこの曲を弾きたい"),
        )
        is CoachInput.ProposeMenu -> proposeMenu(style, input)
        is CoachInput.Interrupt -> interrupt(style, input)
        is CoachInput.IgnoredWarning -> ignored(style, input)
        is CoachInput.DiscussionReply -> discussion(style, input)
        is CoachInput.Feedback -> feedback(style, input)
        is CoachInput.FreeChat -> freeChat(style, input)
        is CoachInput.Farewell -> farewell(style, input)
    }

    private fun greeting(style: TeacherStyle, i: CoachInput.Greeting): CoachTurn {
        val opener = when (style) {
            TeacherStyle.SPARTAN -> "さあ始めましょう。今日はどこを仕上げますか。"
            TeacherStyle.WARM -> "こんにちは。今日も少しずつ進めましょうね。"
            TeacherStyle.THEORIST -> "こんにちは。今日のねらいを確認してから始めましょう。"
            TeacherStyle.PRAGMATIST -> "やあ。早速、今日の通しに向けて動きましょう。"
        }
        val pieceLine = i.piece?.let { "課題は『${it.title}』ですね。" } ?: ""
        return CoachTurn(
            text = "$opener $pieceLine",
            suggestedReplies = listOf("今日のおすすめでお願いします", "弾きたいところがあります"),
        )
    }

    private fun journalReference(style: TeacherStyle, i: CoachInput.JournalReference): CoachTurn {
        // 「ずっと見ていた」ではなく、記録を参照する口調にする。
        val head = "練習記録を見ると、『${i.pieceTitle}』を約${i.minutes}分"
        val methods = if (i.methodsLabel.isBlank()) "練習していますね。" else "、${i.methodsLabel}で練習していますね。"
        val tail = if (i.wantsCheck.isNotBlank()) {
            "「${i.wantsCheck} を見てほしい」とあるので、そこから見ましょうか。"
        } else {
            when (style) {
                TeacherStyle.SPARTAN -> "では、まず通して聴かせてください。"
                TeacherStyle.WARM -> "今日はどこから見ましょうか。"
                TeacherStyle.THEORIST -> "記録を踏まえて、どこを深掘りするか決めましょう。"
                TeacherStyle.PRAGMATIST -> "では続きから効率よくいきましょう。"
            }
        }
        return CoachTurn(
            text = "$head$methods$tail",
            suggestedReplies = if (i.wantsCheck.isNotBlank())
                listOf("その箇所をお願いします", "今日のおすすめで", "別のところを弾きたい")
            else listOf("今日のおすすめでお願いします", "弾きたいところがあります"),
        )
    }

    private fun proposeMenu(style: TeacherStyle, i: CoachInput.ProposeMenu): CoachTurn {
        val head = when (style) {
            TeacherStyle.SPARTAN -> "今日はこれをやります。妥協はなしで。"
            TeacherStyle.WARM -> "今日はこんな流れはどうでしょう。"
            TeacherStyle.THEORIST -> "${i.menu.rationale} 順番にも意味があります。"
            TeacherStyle.PRAGMATIST -> "効率よくいきましょう。今日のメニューです。"
        }
        val body = i.menu.tasks.joinToString("、") { it.title }
        return CoachTurn(
            text = "$head（$body / 約${i.menu.estimatedMinutes}分）まずは最初の課題から弾いてみましょう。",
            kind = MessageKind.MENU,
            suggestedReplies = listOf("弾いてみます", "別のところからにしたい"),
        )
    }

    private fun interrupt(style: TeacherStyle, i: CoachInput.Interrupt): CoachTurn {
        val o = i.target
        val musical = o.type.category == ImprovementCategory.MUSICALITY
        val stop = if (musical) {
            when (style) {
                TeacherStyle.SPARTAN -> "待って。"
                TeacherStyle.WARM -> "あ、ここ少しだけ。"
                TeacherStyle.THEORIST -> "ここで一度止めます。"
                TeacherStyle.PRAGMATIST -> "はい、いったん。"
            }
        } else {
            when (style) {
                TeacherStyle.SPARTAN -> "ストップ。"
                TeacherStyle.WARM -> "あ、いったん止めましょうか。"
                TeacherStyle.THEORIST -> "ここで一度止めます。"
                TeacherStyle.PRAGMATIST -> "はい止めて。"
            }
        }
        val why = when {
            style == TeacherStyle.THEORIST -> "${o.type.displayName}。指標としては${o.type.metric}に表れます。"
            musical -> "${o.type.displayName}が気になります。"
            else -> "${o.type.displayName}になっていますね。"
        }
        val loc = o.measureHint.takeIf { it.isNotBlank() }?.let { "（$it 付近）" } ?: ""
        val replies = if (musical) listOf("やってみます", "どう歌うんですか?", "今は通したい")
        else listOf("はい、直します", "なぜそうなるんですか?", "今はこのまま続けたい")
        return CoachTurn(
            text = "$stop $loc$why ${o.type.feedback}",
            kind = MessageKind.INTERRUPT,
            suggestedReplies = replies,
        )
    }

    private fun ignored(style: TeacherStyle, i: CoachInput.IgnoredWarning): CoachTurn {
        val text = when (style) {
            TeacherStyle.SPARTAN ->
                if (i.consecutiveIgnores >= 2) "……聞いていますか? 同じ指摘を繰り返しています。一度手を止めなさい。"
                else "止めてと言いました。今のうちに直しましょう。"
            TeacherStyle.WARM ->
                "ごめんなさい、もう一度だけ。さっきの箇所、一緒に直したいんです。"
            TeacherStyle.THEORIST ->
                "指摘が伝わっていないようです。続けると癖として固定されます。"
            TeacherStyle.PRAGMATIST ->
                "そのまま進めても本番で崩れます。ここで直した方が早いですよ。"
        }
        return CoachTurn(
            text = text,
            kind = MessageKind.ANGER,
            moodDelta = LessonRules.moodDeltaOnIgnore(style, i.consecutiveIgnores),
            suggestedReplies = listOf("すみません、直します", "わかりました"),
        )
    }

    private fun discussion(style: TeacherStyle, i: CoachInput.DiscussionReply): CoachTurn {
        val obs = i.lastTarget?.type
        val explain = when (style) {
            TeacherStyle.THEORIST ->
                "良い質問です。${obs?.metric ?: "今の指標"}を見ると理由が分かります。${obs?.feedback ?: ""}"
            TeacherStyle.SPARTAN ->
                "理屈より先にやってみましょう。${obs?.feedback ?: "言ったとおりに試してみて。"} 結果で納得できます。"
            TeacherStyle.WARM ->
                "そう感じるんですね。${obs?.feedback ?: ""} 無理のない範囲で試してみましょう。"
            TeacherStyle.PRAGMATIST ->
                "なるほど。ではこうしましょう。${obs?.feedback ?: ""} 通しで効くか試して判断します。"
        }
        return CoachTurn(
            text = explain,
            moodDelta = 0.03f,
            suggestedReplies = listOf("やってみます", "やっぱり別の方法がいい"),
        )
    }

    private fun feedback(style: TeacherStyle, i: CoachInput.Feedback): CoachTurn {
        val e = i.evaluation
        val head = if (i.achieved) {
            when (style) {
                TeacherStyle.SPARTAN -> "よし、合格です。"
                TeacherStyle.WARM -> "すごく良くなりました！"
                TeacherStyle.THEORIST -> "数値も改善しています。達成です。"
                TeacherStyle.PRAGMATIST -> "OK、これで次へ進めます。"
            }
        } else {
            when (style) {
                TeacherStyle.SPARTAN -> "まだです。もう一段。"
                TeacherStyle.WARM -> "惜しいですね、あと少し。"
                TeacherStyle.THEORIST -> "改善の余地が指標に出ています。"
                TeacherStyle.PRAGMATIST -> "悪くない。要点だけ直しましょう。"
            }
        }
        val top = e.topTarget
        val detail = top?.let { "（スコア${e.score}／注目: ${it.type.displayName}）" }
            ?: "（スコア${e.score}）"
        val next = if (i.achieved) {
            val upside = e.targets.firstOrNull { it.type.category != ImprovementCategory.TECHNICAL }
            if (upside != null) "次は『${upside.type.displayName}』を意識すると、もっと良くなります。"
            else "次の課題に進みましょう。"
        } else {
            e.topTechnical?.type?.feedback ?: top?.type?.feedback ?: "もう一度同じところを。"
        }
        return CoachTurn(
            text = "$head $detail $next",
            kind = MessageKind.DIAGNOSIS,
            suggestedReplies = if (i.achieved) listOf("次へ", "今日はここまでにする")
            else listOf("もう一度弾く", "やり方を変えたい"),
        )
    }

    private fun freeChat(style: TeacherStyle, i: CoachInput.FreeChat): CoachTurn {
        val t = i.userText
        val wantPlay = listOf("弾", "ここ", "この曲", "練習").any { t.contains(it) }
        val reply = when {
            wantPlay -> "いいですね、ではその部分から弾いてみましょう。"
            style == TeacherStyle.WARM -> "うんうん、なるほど。焦らずいきましょう。"
            style == TeacherStyle.THEORIST -> "なるほど。では具体的に何が起きているか、弾いて確かめましょう。"
            style == TeacherStyle.SPARTAN -> "話はわかりました。まず弾いて見せてください。"
            else -> "了解です。手を動かしながら考えましょう。"
        }
        return CoachTurn(
            text = reply,
            suggestedReplies = listOf("弾いてみます", "今日のメニューは?"),
        )
    }

    private fun farewell(style: TeacherStyle, i: CoachInput.Farewell): CoachTurn {
        val text = when (style) {
            TeacherStyle.SPARTAN -> "今日は${i.achievedCount}個こなしました。次までに復習を。お疲れさま。"
            TeacherStyle.WARM -> "今日もよく頑張りました（達成${i.achievedCount}個）。少しずつ確実に進んでいますよ。"
            TeacherStyle.THEORIST -> "本日の到達: 課題${i.achievedCount}個。記録を残しておきます。"
            TeacherStyle.PRAGMATIST -> "${i.achievedCount}個クリア。良いペースです。また通しましょう。"
        }
        return CoachTurn(text = text, kind = MessageKind.SYSTEM)
    }

    private fun tail(style: TeacherStyle): String = when (style) {
        TeacherStyle.SPARTAN -> "やるべきことは明確です。"
        TeacherStyle.WARM -> "一緒に埋めていきましょう。"
        TeacherStyle.THEORIST -> "原因から順に対処します。"
        TeacherStyle.PRAGMATIST -> "要点だけ押さえます。"
    }
}
