package ai.pianisticism.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 計画生成。締切・先生スタイル・学習方針・曲分析から計画を立てる。
 * 多くの先生は全体期間の半分の時期に「一通り弾ける」ことを目指す（midpoint）。
 * 曲は繰り返しを持つため、単純に時間を半分にすれば半分弾けるわけではない点を、
 * テクニカル要素ベースの部分練習で積み上げる前提で組む。
 */
object PlanGenerator {

    fun generate(goal: Goal, today: LocalDate = goal.startedOn): Plan {
        val totalDays = ChronoUnit.DAYS.between(today, goal.deadline).coerceAtLeast(7)
        val style = goal.teacherStyle

        // 通し練習を好む先生ほど中間目標（一通り弾ける）が前倒しになる。
        val midFraction = (0.5f - (style.throughPlayBias - 0.5f) * 0.3f).coerceIn(0.32f, 0.6f)
        val midpoint = today.plusDays((totalDays * midFraction).toLong())

        val foundationTasks = buildList {
            val basicsWanted =
                goal.focus == LearningFocus.BASICS_FIRST || style.basicsBias >= 0.45f
            if (basicsWanted) add(PracticeKind.BASICS)
            add(PracticeKind.HAND_SEPARATE)
            add(PracticeKind.SECTION_LOOP)
            add(PracticeKind.SLOW_TEMPO)
            if (style == TeacherStyle.SPARTAN) add(PracticeKind.RHYTHM_VARIATION)
            // 実践派は前半から通しを少し入れる。
            if (style.throughPlayBias >= 0.7f) add(PracticeKind.THROUGH_PLAY)
        }

        val polishTasks = listOf(
            PracticeKind.THROUGH_PLAY,
            PracticeKind.EXPRESSION,
            PracticeKind.SLOW_TEMPO,
            PracticeKind.SECTION_LOOP,
        )

        val hotspots = goal.piece.sections
            .filter { it.techniques.isNotEmpty() }
            .sortedByDescending { it.techniques.size }

        val foundationMilestones = buildList {
            hotspots.take(2).forEachIndexed { i, sec ->
                val d = today.plusDays((totalDays * midFraction * (0.4f + 0.2f * i)).toLong())
                val tech = sec.techniques.first().kind.label
                add(Milestone(d, "${sec.label} の難所（$tech）を片手で克服"))
            }
            add(Milestone(midpoint, "全体を通して（ゆっくり・両手で）一通り弾ける【中間目標】"))
        }.sortedBy { it.date }

        val polishMilestones = listOf(
            Milestone(
                midpoint.plusDays(((totalDays - (totalDays * midFraction)) * 0.5f).toLong()),
                "本番テンポの80%で最後まで通せる",
            ),
            Milestone(
                goal.deadline.minusDays(2),
                "雰囲気を作り込み、本番想定で通せる",
            ),
        )

        val foundationSummary = buildString {
            append("難所を分解し、")
            if (PracticeKind.BASICS in foundationTasks) append("基礎練習で土台を作りつつ、")
            append("片手・部分・ゆっくりで精度を上げる期間。")
            if (style.throughPlayBias >= 0.7f) append("早めに通しも織り交ぜる。")
        }

        return Plan(
            goal = goal,
            createdOn = today,
            midpoint = midpoint,
            phases = listOf(
                PlanPhase(
                    kind = PhaseKind.FOUNDATION,
                    start = today,
                    end = midpoint,
                    summary = foundationSummary,
                    taskKinds = foundationTasks,
                    milestones = foundationMilestones,
                ),
                PlanPhase(
                    kind = PhaseKind.POLISH,
                    start = midpoint,
                    end = goal.deadline,
                    summary = "通し練習で流れを作り、強弱・ペダル・雰囲気を仕上げる期間。",
                    taskKinds = polishTasks,
                    milestones = polishMilestones,
                ),
            ),
        )
    }
}

/** いま計画上どのフェーズか。 */
fun Plan.currentPhase(today: LocalDate): PlanPhase =
    if (today.isBefore(midpoint)) phases.first() else phases.last()

/** 計画開始から締切までで、いまどの位置か 0..1。 */
fun Plan.timelineProgress(today: LocalDate): Float {
    val total = ChronoUnit.DAYS.between(createdOn, goal.deadline).coerceAtLeast(1)
    val elapsed = ChronoUnit.DAYS.between(createdOn, today).coerceIn(0, total)
    return elapsed.toFloat() / total
}

/**
 * ギャップ分析。計画上「今あるべき熟練度」と現状の差分を出し、練習メニューを推奨する。
 */
object GapAnalyzer {

    fun analyze(plan: Plan, proficiency: ProficiencySnapshot, today: LocalDate): GapAnalysis {
        val beforeMid = today.isBefore(plan.midpoint)
        val totalToMid = ChronoUnit.DAYS.between(plan.createdOn, plan.midpoint).coerceAtLeast(1)
        val midToEnd = ChronoUnit.DAYS.between(plan.midpoint, plan.goal.deadline).coerceAtLeast(1)

        // 中間目標で 0.6、締切で 1.0 を期待値とする。
        val expectedOverall = if (beforeMid) {
            val f = ChronoUnit.DAYS.between(plan.createdOn, today).toFloat() / totalToMid
            (0.6f * f).coerceIn(0f, 0.6f)
        } else {
            val f = ChronoUnit.DAYS.between(plan.midpoint, today).toFloat() / midToEnd
            (0.6f + 0.4f * f).coerceIn(0.6f, 1f)
        }

        val gaps = buildList {
            add(SkillGap("全体の完成度", expectedOverall, proficiency.overall, priority = 1))
            // 最も弱いセクション2つ。
            proficiency.perSection.entries
                .sortedBy { it.value }
                .take(2)
                .forEach { (idx, value) ->
                    val sec = plan.goal.piece.sections.getOrNull(idx)
                    add(
                        SkillGap(
                            label = "${sec?.label ?: "第${idx + 1}部"} の精度",
                            target = expectedOverall,
                            current = value,
                            priority = 2,
                        )
                    )
                }
            add(
                SkillGap(
                    "テンポの到達",
                    target = if (beforeMid) 0.6f else 0.9f,
                    current = proficiency.tempoAchievedPct,
                    priority = 3,
                )
            )
        }.sortedWith(compareByDescending<SkillGap> { it.gap }.thenBy { it.priority })

        val phaseLabel = if (beforeMid) "前半（基礎・部分）" else "後半（通し・仕上げ）"
        val summary = buildString {
            append("いまは$phaseLabel の時期です。")
            val biggest = gaps.firstOrNull { it.gap > 0.05f }
            if (biggest != null) {
                append("特に『${biggest.label}』が計画よりやや遅れています。")
            } else {
                append("計画どおり進んでいます。")
            }
        }

        val menu = MenuBuilder.build(plan, proficiency, gaps, today)
        return GapAnalysis(summary, gaps, menu)
    }
}

/** ギャップとフェーズから練習メニューを組み立てる。 */
object MenuBuilder {

    fun build(
        plan: Plan,
        proficiency: ProficiencySnapshot,
        gaps: List<SkillGap>,
        today: LocalDate,
    ): PracticeMenu {
        val beforeMid = today.isBefore(plan.midpoint)
        val style = plan.goal.teacherStyle
        val piece = plan.goal.piece
        val weakestIdx = proficiency.perSection.minByOrNull { it.value }?.key ?: 0
        val weakSec = piece.sections.getOrNull(weakestIdx)

        val tasks = buildList {
            if (beforeMid) {
                if (style.basicsBias >= 0.45f || plan.goal.focus == LearningFocus.BASICS_FIRST) {
                    add(
                        PracticeTask(
                            PracticeKind.BASICS,
                            "ハノン / チェルニーで指の土台",
                            "ゆっくり粒を揃えて。今日は脱力を意識。",
                            estimatedMinutes = 5,
                        )
                    )
                }
                add(
                    PracticeTask(
                        PracticeKind.HAND_SEPARATE,
                        "${weakSec?.label ?: "難所"} を片手で",
                        "右手・左手を分けて、止まらず弾けるテンポまで落とす。",
                        targetSectionIndex = weakestIdx,
                        estimatedMinutes = 7,
                    )
                )
                add(
                    PracticeTask(
                        PracticeKind.SECTION_LOOP,
                        "${weakSec?.label ?: "難所"} の2小節ループ",
                        weakSec?.techniques?.firstOrNull()?.let { "『${it.kind.label}』を重点的に。" }
                            ?: "崩れる箇所だけ取り出して繰り返す。",
                        targetSectionIndex = weakestIdx,
                        estimatedMinutes = 6,
                    )
                )
                if (style.throughPlayBias >= 0.7f) {
                    add(
                        PracticeTask(
                            PracticeKind.THROUGH_PLAY,
                            "ゆっくり通し（実践派）",
                            "止まっても良いので全体の流れを掴む。",
                            estimatedMinutes = 7,
                        )
                    )
                }
            } else {
                add(
                    PracticeTask(
                        PracticeKind.THROUGH_PLAY,
                        "通し練習",
                        "本番テンポの80%で最後まで。止まらないことを優先。",
                        estimatedMinutes = 8,
                    )
                )
                add(
                    PracticeTask(
                        PracticeKind.SECTION_LOOP,
                        "${weakSec?.label ?: "弱点"} の集中修正",
                        "通しで崩れた箇所だけ取り出して直す。",
                        targetSectionIndex = weakestIdx,
                        estimatedMinutes = 6,
                    )
                )
                add(
                    PracticeTask(
                        PracticeKind.EXPRESSION,
                        "強弱と雰囲気作り",
                        "歌うところ・落ち着くところのコントラストを付ける。",
                        estimatedMinutes = 6,
                    )
                )
            }
        }

        val title = if (beforeMid) "今日のメニュー（基礎・部分）" else "今日のメニュー（仕上げ）"
        val rationale = gaps.firstOrNull { it.gap > 0.05f }
            ?.let { "『${it.label}』のギャップを埋めるために組みました。" }
            ?: "計画の${if (beforeMid) "前半" else "後半"}に沿って組みました。"

        return PracticeMenu(title, rationale, tasks)
    }
}
