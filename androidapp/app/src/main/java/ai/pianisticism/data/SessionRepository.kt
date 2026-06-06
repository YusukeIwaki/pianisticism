package ai.pianisticism.data

import ai.pianisticism.domain.Goal
import ai.pianisticism.domain.LessonRecord
import ai.pianisticism.domain.Plan
import ai.pianisticism.domain.PlanGenerator
import ai.pianisticism.domain.PracticeSession
import ai.pianisticism.domain.ProficiencySnapshot
import ai.pianisticism.mock.MockProgress
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

/**
 * プロトタイプ用のインメモリ・リポジトリ。
 * 目標・計画・練習/レッスン記録を保持し、熟練度（現状観測のモック）を提供する。
 * プロセス生存中のみ保持（永続化は今後の課題）。
 */
class SessionRepository {

    private val _goal = MutableStateFlow<Goal?>(null)
    val goal: StateFlow<Goal?> = _goal.asStateFlow()

    private val _plan = MutableStateFlow<Plan?>(null)
    val plan: StateFlow<Plan?> = _plan.asStateFlow()

    private val _practiceSessions = MutableStateFlow<List<PracticeSession>>(emptyList())
    val practiceSessions: StateFlow<List<PracticeSession>> = _practiceSessions.asStateFlow()

    private val _lessonRecords = MutableStateFlow<List<LessonRecord>>(emptyList())
    val lessonRecords: StateFlow<List<LessonRecord>> = _lessonRecords.asStateFlow()

    /** モック上達のための累積活動量。 */
    private var lessonAchievedCount: Int = 0

    fun startGoal(goal: Goal) {
        _goal.value = goal
        _plan.value = PlanGenerator.generate(goal, goal.startedOn)
        _practiceSessions.value = emptyList()
        _lessonRecords.value = emptyList()
        lessonAchievedCount = 0
    }

    fun addPracticeSession(session: PracticeSession) {
        _practiceSessions.value = _practiceSessions.value + session
    }

    fun addLessonRecord(record: LessonRecord) {
        _lessonRecords.value = _lessonRecords.value + record
        lessonAchievedCount += record.achievedTaskCount
    }

    /** 現状観測（熟練度）のスナップショット。練習・レッスン回数で漸近的に上達する。 */
    fun currentProficiency(today: LocalDate = LocalDate.now()): ProficiencySnapshot? {
        val piece = _goal.value?.piece ?: return null
        return MockProgress.snapshot(
            piece = piece,
            practiceCount = _practiceSessions.value.size,
            lessonAchievedCount = lessonAchievedCount,
            today = today,
        )
    }
}
