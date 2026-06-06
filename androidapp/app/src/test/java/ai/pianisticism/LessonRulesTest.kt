package ai.pianisticism

import ai.pianisticism.domain.Evaluation
import ai.pianisticism.domain.ImprovementRequestTarget
import ai.pianisticism.domain.ImprovementRequestType
import ai.pianisticism.domain.LessonRules
import ai.pianisticism.domain.PerformanceFeatures
import ai.pianisticism.domain.TeacherStyle
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LessonRulesTest {

    private fun target(sev: Float) = ImprovementRequestTarget(ImprovementRequestType.LEFT_HAND_RUSH, sev, "1–4小節")

    @Test
    fun spartanInterruptsOnSevereBreakdown() {
        assertTrue(LessonRules.shouldInterrupt(TeacherStyle.SPARTAN, target(0.8f)))
    }

    @Test
    fun warmTeacherIgnoresMinorIssue() {
        assertFalse(LessonRules.shouldInterrupt(TeacherStyle.WARM, target(0.1f)))
    }

    @Test
    fun ignoringRepeatedlyAngersMore() {
        val first = LessonRules.moodDeltaOnIgnore(TeacherStyle.SPARTAN, 1)
        val third = LessonRules.moodDeltaOnIgnore(TeacherStyle.SPARTAN, 3)
        assertTrue(first < 0f)
        assertTrue("無視が続くほど機嫌が下がる", third < first)
    }

    @Test
    fun spartanAngersMoreThanWarm() {
        val spartan = LessonRules.moodDeltaOnIgnore(TeacherStyle.SPARTAN, 2)
        val warm = LessonRules.moodDeltaOnIgnore(TeacherStyle.WARM, 2)
        assertTrue(spartan < warm)
    }

    @Test
    fun achievedRequiresHighScoreAndLowTechnical() {
        val good = Evaluation(85, PerformanceFeatures.IDEAL, listOf(target(0.2f)))
        val badScore = Evaluation(50, PerformanceFeatures.IDEAL, emptyList())
        val severeTechnical = Evaluation(85, PerformanceFeatures.IDEAL, listOf(target(0.8f)))
        assertTrue(LessonRules.isAchieved(good))
        assertFalse(LessonRules.isAchieved(badScore))
        assertFalse(LessonRules.isAchieved(severeTechnical))
    }

    @Test
    fun inactivityTriggersAtThreeMinutes() {
        assertFalse(LessonRules.isInactive(179))
        assertTrue(LessonRules.isInactive(180))
        assertTrue(LessonRules.isInactive(181))
    }
}
