package ai.pianisticism

import ai.pianisticism.domain.ImprovementRequestType
import ai.pianisticism.domain.PerformanceCapture
import ai.pianisticism.domain.PracticeContext
import ai.pianisticism.domain.TeacherStyle
import ai.pianisticism.mock.MockEvaluator
import ai.pianisticism.mock.MockFeatureExtractor
import ai.pianisticism.mock.MockLibrary
import ai.pianisticism.mock.MockProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MockEngineTest {

    private val piece = MockLibrary.byId("beethoven_fur_elise")!!
    private val bach = MockLibrary.byId("bach_minuet_g")!! // ペダル課題なし

    @Test
    fun extractorIsDeterministicForSameSeed() {
        val ext = MockFeatureExtractor()
        val cap = PerformanceCapture(durationSec = 20, noteCount = 80, seed = 42L)
        val c = PracticeContext(piece, null, TeacherStyle.WARM, 0, 0.3f)
        val a = ext.extract(cap, c)
        val b = ext.extract(cap, c)
        assertEquals(a, b)
    }

    @Test
    fun evaluatorScoreInRange() {
        val ext = MockFeatureExtractor()
        val ev = MockEvaluator()
        repeat(50) { i ->
            val cap = PerformanceCapture(20, 80, seed = i.toLong())
            val c = PracticeContext(piece, null, TeacherStyle.WARM, 0, 0.5f)
            val e = ev.evaluate(ext.extract(cap, c), c)
            assertTrue("score=${e.score}", e.score in 0..100)
            assertTrue(e.targets.size <= 3)
        }
    }

    @Test
    fun higherProficiencyScoresHigherOnAverage() {
        val ext = MockFeatureExtractor()
        val ev = MockEvaluator()
        fun avg(prof: Float): Double {
            var sum = 0
            val n = 80
            repeat(n) { i ->
                val cap = PerformanceCapture(20, 80, seed = (i * 7 + 1).toLong())
                val c = PracticeContext(piece, null, TeacherStyle.WARM, 0, prof)
                sum += ev.evaluate(ext.extract(cap, c), c).score
            }
            return sum.toDouble() / n
        }
        assertTrue("熟練度が高いほど平均スコアが高いはず", avg(0.9f) > avg(0.1f))
    }

    @Test
    fun pedalIssueOnlyWhenPieceHasPedalTechnique() {
        val ext = MockFeatureExtractor()
        val ev = MockEvaluator()
        repeat(60) { i ->
            val cap = PerformanceCapture(20, 80, seed = i.toLong())
            val c = PracticeContext(bach, null, TeacherStyle.WARM, 0, 0.1f)
            val e = ev.evaluate(ext.extract(cap, c), c)
            assertFalse(
                "ペダル課題の無い曲でペダル故障点が出てはいけない",
                e.targets.any { it.type == ImprovementRequestType.MUDDY_PEDAL },
            )
        }
    }

    @Test
    fun progressGrowsWithActivityAndSectionsAreStable() {
        val today = LocalDate.of(2026, 1, 1)
        val low = MockProgress.snapshot(piece, 0, 0, today)
        val high = MockProgress.snapshot(piece, 20, 10, today)
        assertTrue(high.overall > low.overall)

        val a = MockProgress.snapshot(piece, 5, 2, today)
        val b = MockProgress.snapshot(piece, 5, 2, today)
        assertEquals(a.perSection, b.perSection)
    }
}
