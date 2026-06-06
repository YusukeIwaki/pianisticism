package ai.pianisticism

import ai.pianisticism.domain.Goal
import ai.pianisticism.domain.GapAnalyzer
import ai.pianisticism.domain.LearningFocus
import ai.pianisticism.domain.PhaseKind
import ai.pianisticism.domain.PlanGenerator
import ai.pianisticism.domain.PracticeKind
import ai.pianisticism.domain.TeacherStyle
import ai.pianisticism.mock.MockLibrary
import ai.pianisticism.mock.MockProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PlannerTest {

    private val today = LocalDate.of(2026, 1, 1)

    private fun goal(style: TeacherStyle, days: Long = 90): Goal = Goal(
        piece = MockLibrary.byId("beethoven_fur_elise")!!,
        deadline = today.plusDays(days),
        teacherStyle = style,
        focus = LearningFocus.BALANCED,
        startedOn = today,
    )

    @Test
    fun midpointIsBetweenStartAndDeadline() {
        val plan = PlanGenerator.generate(goal(TeacherStyle.WARM), today)
        assertTrue(plan.midpoint.isAfter(today))
        assertTrue(plan.midpoint.isBefore(plan.goal.deadline))
        assertEquals(2, plan.phases.size)
        assertEquals(PhaseKind.FOUNDATION, plan.phases.first().kind)
        assertEquals(plan.midpoint, plan.phases.first().end)
    }

    @Test
    fun pragmatistAimsForThroughPlayEarlierThanSpartan() {
        val pragmatist = PlanGenerator.generate(goal(TeacherStyle.PRAGMATIST), today).midpoint
        val spartan = PlanGenerator.generate(goal(TeacherStyle.SPARTAN), today).midpoint
        assertTrue("実践派の中間目標はスパルタより前倒しのはず", pragmatist.isBefore(spartan))
    }

    @Test
    fun pragmatistIncludesThroughPlayInFoundation() {
        val plan = PlanGenerator.generate(goal(TeacherStyle.PRAGMATIST), today)
        assertTrue(plan.phases.first().taskKinds.contains(PracticeKind.THROUGH_PLAY))
    }

    @Test
    fun planAlwaysHasMilestones() {
        TeacherStyle.entries.forEach { style ->
            val plan = PlanGenerator.generate(goal(style), today)
            assertTrue("マイルストーンが空", plan.allMilestones.isNotEmpty())
        }
    }

    @Test
    fun gapAnalysisRecommendsHandSeparateEarlyAndThroughPlayLate() {
        val plan = PlanGenerator.generate(goal(TeacherStyle.WARM), today)
        val lowProf = MockProgress.snapshot(plan.goal.piece, practiceCount = 0, lessonAchievedCount = 0, today = today)

        val early = GapAnalyzer.analyze(plan, lowProf, today.plusDays(3))
        assertTrue(early.recommendedMenu.tasks.any { it.kind == PracticeKind.HAND_SEPARATE })

        val late = GapAnalyzer.analyze(plan, lowProf, plan.midpoint.plusDays(5))
        assertTrue(late.recommendedMenu.tasks.any { it.kind == PracticeKind.THROUGH_PLAY })
    }

    @Test
    fun gapIsPositiveWhenBehindSchedule() {
        val plan = PlanGenerator.generate(goal(TeacherStyle.THEORIST), today)
        val lowProf = MockProgress.snapshot(plan.goal.piece, practiceCount = 0, lessonAchievedCount = 0, today = today)
        val gap = GapAnalyzer.analyze(plan, lowProf, plan.midpoint)
        assertTrue("締切が近いのに未熟ならギャップが出るはず", gap.gaps.any { it.gap > 0f })
    }
}
