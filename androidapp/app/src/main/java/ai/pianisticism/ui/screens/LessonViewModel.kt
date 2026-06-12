package ai.pianisticism.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ai.pianisticism.data.AppGraph
import ai.pianisticism.domain.ChatMessage
import ai.pianisticism.domain.CoachInput
import ai.pianisticism.domain.CoachTurn
import ai.pianisticism.domain.Evaluation
import ai.pianisticism.domain.ImprovementRequestTarget
import ai.pianisticism.domain.ImprovementRequestNote
import ai.pianisticism.domain.GapAnalyzer
import ai.pianisticism.domain.LessonPhase
import ai.pianisticism.domain.LessonRecord
import ai.pianisticism.domain.LessonRules
import ai.pianisticism.domain.MessageKind
import ai.pianisticism.domain.PracticeContext
import ai.pianisticism.domain.PracticeMenu
import ai.pianisticism.domain.PracticeTask
import ai.pianisticism.domain.Speaker
import ai.pianisticism.domain.TeacherMood
import ai.pianisticism.domain.TeacherStyle
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

data class LessonUiState(
    val available: Boolean = true,
    val phase: LessonPhase = LessonPhase.GREETING,
    val teacherName: String = "",
    val pieceTitle: String = "",
    val messages: List<ChatMessage> = emptyList(),
    val mood: TeacherMood = TeacherMood.NEUTRAL,
    val menu: PracticeMenu? = null,
    val currentTaskIndex: Int = 0,
    val suggestedReplies: List<String> = emptyList(),
    val practiceActive: Boolean = false,
    val practiceProgress: Float = 0f,
    val pendingTarget: ImprovementRequestTarget? = null,
    val secondsSinceActivity: Int = 0,
    val showEndConfirm: Boolean = false,
    val showInactivityPrompt: Boolean = false,
    val ended: Boolean = false,
    val achievedCount: Int = 0,
) {
    val currentTask: PracticeTask? get() = menu?.tasks?.getOrNull(currentTaskIndex)
}

class LessonViewModel : ViewModel() {

    private val repo = AppGraph.repository
    private val engine = AppGraph.diagnosisEngine
    private val coach = AppGraph.aiCoach

    private val _state = MutableStateFlow(LessonUiState())
    val state: StateFlow<LessonUiState> = _state.asStateFlow()

    /** 画面側が拾って TTS で読み上げる発話。 */
    private val _speak = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val speak: SharedFlow<String> = _speak

    private val style: TeacherStyle = repo.goal.value?.teacherStyle ?: TeacherStyle.WARM
    private var msgId = 0L
    private var attempt = 0
    private var interruptedThisTake = false
    private var ignoreTaps = 0
    private var consecutiveIgnores = 0
    private val improveNotes = linkedMapOf<String, ImprovementRequestNote>()
    private val focusAreas = linkedSetOf<String>()
    private var startMillis = 0L
    private var started = false
    private var tickerJob: Job? = null

    fun startIfNeeded(today: LocalDate = LocalDate.now()) {
        if (started) return
        started = true
        val goal = repo.goal.value
        if (goal == null) {
            _state.value = _state.value.copy(available = false)
            return
        }
        startMillis = System.currentTimeMillis()
        _state.value = _state.value.copy(
            teacherName = style.displayName,
            pieceTitle = goal.piece.title,
        )
        addTurn(coach.reply(style, CoachInput.Greeting(goal.piece, repo.plan.value != null)))
        // 直近の自主練習日誌があれば、文脈として参照する（常時監視ではなく記録を見る口調）。
        repo.practiceSessions.value.lastOrNull()?.let { last ->
            addTurn(
                coach.reply(
                    style,
                    CoachInput.JournalReference(
                        pieceTitle = last.pieceTitle,
                        minutes = last.minutes,
                        methodsLabel = last.methods.joinToString("・") { it.label },
                        wantsCheck = last.wantsCheck,
                    ),
                )
            )
        }
        startTicker()
    }

    /* ---- ユーザ入力 ---------------------------------------------------- */

    fun onUserText(raw: String) {
        val text = raw.trim()
        if (text.isEmpty()) return
        resetActivity()
        pushMessage(Speaker.STUDENT, text)
        route(text)
    }

    fun onSuggestedReply(text: String) = onUserText(text)

    private fun route(text: String) {
        val s = _state.value
        // 先生が指摘して返答待ちのとき。
        if (s.pendingTarget != null) {
            when {
                isComply(text) -> {
                    bumpMood(LessonRules.moodDeltaOnComply())
                    consecutiveIgnores = 0
                    ignoreTaps = 0
                    _state.value = _state.value.copy(pendingTarget = null, phase = LessonPhase.PRACTICING)
                    pushMessage(Speaker.TEACHER, "では、その箇所を意識してもう一度どうぞ。", MessageKind.TALK)
                    emitSpeak("では、その箇所を意識してもう一度どうぞ。")
                }
                isArgue(text) -> {
                    _state.value = _state.value.copy(phase = LessonPhase.DISCUSSION)
                    addTurn(coach.reply(style, CoachInput.DiscussionReply(text, s.pendingTarget)))
                    _state.value = _state.value.copy(pendingTarget = null)
                }
                else -> addTurn(coach.reply(style, CoachInput.FreeChat(text)))
            }
            return
        }
        when {
            wantsMenu(text) -> proposeMenu()
            wantsPlay(text) -> startPractice(_state.value.currentTaskIndex)
            wantsEnd(text) -> requestEndLesson()
            s.phase == LessonPhase.FEEDBACK && isNext(text) -> advanceAfterFeedback()
            s.phase == LessonPhase.FEEDBACK && isRetry(text) -> startPractice(s.currentTaskIndex)
            else -> addTurn(coach.reply(style, CoachInput.FreeChat(text)))
        }
    }

    fun proposeMenu(today: LocalDate = LocalDate.now()) {
        val plan = repo.plan.value
        val prof = repo.currentProficiency(today)
        if (plan == null || prof == null) {
            addTurn(coach.reply(style, CoachInput.FreeChat("メニュー")))
            return
        }
        _state.value = _state.value.copy(phase = LessonPhase.GAP_ANALYSIS)
        val gap = GapAnalyzer.analyze(plan, prof, today)
        addTurn(coach.reply(style, CoachInput.GapNarration(gap)))
        _state.value = _state.value.copy(
            phase = LessonPhase.MENU_PROPOSAL,
            menu = gap.recommendedMenu,
            currentTaskIndex = 0,
        )
        addTurn(coach.reply(style, CoachInput.ProposeMenu(gap.recommendedMenu)))
    }

    fun startPractice(taskIndex: Int) {
        resetActivity()
        val menu = _state.value.menu
        val idx = taskIndex.coerceIn(0, (menu?.tasks?.lastIndex ?: 0).coerceAtLeast(0))
        attempt += 1
        interruptedThisTake = false
        ignoreTaps = 0
        _state.value = _state.value.copy(
            phase = LessonPhase.PRACTICING,
            practiceActive = true,
            practiceProgress = 0f,
            currentTaskIndex = idx,
            pendingTarget = null,
            // 演奏中は下部の演奏パッドに「弾き終える」ボタンがあるため、返信候補は空に。
            // 先生が指摘（Interrupt）すると、その応答候補がここに入る。
            suggestedReplies = emptyList(),
        )
        val task = menu?.tasks?.getOrNull(idx)
        val msg = task?.let { "では『${it.title}』をどうぞ。${it.instruction}" } ?: "では弾いてみましょう。"
        pushMessage(Speaker.TEACHER, msg)
        emitSpeak(msg)
        // 演奏区間はマイクで聴く（実装が実マイクならここから録音される）
        engine.startListening()
    }

    /** 演奏パッドのタップ＝「弾いている」シミュレーション。 */
    fun onPracticeTap() {
        if (!_state.value.practiceActive) return
        resetActivity()
        val s = _state.value
        val progress = (s.practiceProgress + 0.14f).coerceAtMost(1f)
        _state.value = s.copy(practiceProgress = progress)

        if (s.pendingTarget != null) {
            // 指摘を無視して弾き続けている。
            ignoreTaps += 1
            if (ignoreTaps >= 2) {
                ignoreTaps = 0
                consecutiveIgnores += 1
                addTurn(coach.reply(style, CoachInput.IgnoredWarning(consecutiveIgnores, s.pendingTarget)))
            }
            return
        }

        if (!interruptedThisTake && progress in 0.25f..0.85f) {
            maybeInterrupt()
        }
        if (progress >= 1f) finishTake()
    }

    fun onPracticeDone() {
        if (_state.value.practiceActive) finishTake()
    }

    private fun maybeInterrupt() {
        val goal = repo.goal.value ?: return
        val prof = repo.currentProficiency()?.overall ?: 0.3f
        val ctx = PracticeContext(goal.piece, _state.value.currentTask, style, attempt, prof)
        val eval = engine.diagnose(durationSec = 4, context = ctx)
        // 「工夫の余地」は弾き終えた後のコメント扱い。演奏中に止めるのは崩れ/音楽性のみ。
        val target = eval.interruptible ?: return
        if (LessonRules.shouldInterrupt(style, target)) {
            interruptedThisTake = true
            ignoreTaps = 0
            recordTarget(target)
            _state.value = _state.value.copy(phase = LessonPhase.FEEDBACK, pendingTarget = target)
            addTurn(coach.reply(style, CoachInput.Interrupt(target)))
        }
    }

    private fun finishTake() {
        val goal = repo.goal.value ?: return
        val prof = repo.currentProficiency()?.overall ?: 0.3f
        val ctx = PracticeContext(goal.piece, _state.value.currentTask, style, attempt, prof)
        val eval = engine.diagnose(durationSec = _state.value.currentTask?.estimatedMinutes?.times(6) ?: 20, context = ctx)
        engine.stopListening()
        val achieved = LessonRules.isAchieved(eval)
        eval.topTarget?.let { recordTarget(it) }
        _state.value.currentTask?.let { focusAreas.add(it.title) }

        _state.value = _state.value.copy(
            phase = LessonPhase.FEEDBACK,
            practiceActive = false,
            practiceProgress = 0f,
            pendingTarget = null,
            achievedCount = _state.value.achievedCount + if (achieved) 1 else 0,
        )
        if (achieved) _state.value.currentTask?.let { it.done = true }
        addTurn(coach.reply(style, CoachInput.Feedback(eval, achieved)))
    }

    private fun advanceAfterFeedback() {
        val menu = _state.value.menu ?: return run { requestEndLesson() }
        val next = _state.value.currentTaskIndex + 1
        if (next <= menu.tasks.lastIndex) {
            startPractice(next)
        } else {
            pushMessage(Speaker.TEACHER, "メニューはひと通り終わりました。ギャップを見直しましょう。")
            proposeMenu()
        }
    }

    /* ---- 終了・無活動 -------------------------------------------------- */

    fun requestEndLesson() {
        _state.value = _state.value.copy(showEndConfirm = true)
    }

    fun dismissEndConfirm() {
        _state.value = _state.value.copy(showEndConfirm = false)
    }

    fun confirmEndLesson() {
        _state.value = _state.value.copy(showEndConfirm = false)
        endLesson()
    }

    fun dismissInactivity() {
        resetActivity()
        _state.value = _state.value.copy(showInactivityPrompt = false)
    }

    fun confirmInactivityEnd() {
        _state.value = _state.value.copy(showInactivityPrompt = false)
        endLesson()
    }

    private fun endLesson() {
        if (_state.value.ended) return
        tickerJob?.cancel()
        engine.stopListening()
        val durationMin = ((System.currentTimeMillis() - startMillis) / 60000L).toInt().coerceAtLeast(1)
        repo.addLessonRecord(
            LessonRecord(
                at = LocalDateTime.now(),
                durationMin = durationMin,
                menuTitle = _state.value.menu?.title ?: "（会話のみ）",
                improveNotes = improveNotes.values.toList(),
                focusAreas = focusAreas.toList(),
                achievedTaskCount = _state.value.achievedCount,
                finalMoodLabel = _state.value.mood.label,
                summary = "達成${_state.value.achievedCount}件 / 重点${focusAreas.size}箇所",
            )
        )
        _state.value = _state.value.copy(phase = LessonPhase.SUMMARY, practiceActive = false)
        val turn = coach.reply(
            style,
            CoachInput.Farewell(_state.value.achievedCount, _state.value.mood.label),
        )
        addTurn(turn)
        _state.value = _state.value.copy(phase = LessonPhase.ENDED, ended = true, suggestedReplies = emptyList())
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (!_state.value.ended) {
                delay(1000)
                val s = _state.value
                if (s.ended || s.showInactivityPrompt) continue
                val sec = s.secondsSinceActivity + 1
                _state.value = s.copy(secondsSinceActivity = sec)
                if (LessonRules.isInactive(sec)) {
                    _state.value = _state.value.copy(showInactivityPrompt = true)
                }
            }
        }
    }

    private fun resetActivity() {
        _state.value = _state.value.copy(secondsSinceActivity = 0)
    }

    /* ---- ヘルパ -------------------------------------------------------- */

    private fun addTurn(turn: CoachTurn) {
        pushMessage(Speaker.TEACHER, turn.text, turn.kind)
        if (turn.moodDelta != 0f) bumpMood(turn.moodDelta)
        _state.value = _state.value.copy(suggestedReplies = turn.suggestedReplies)
        emitSpeak(turn.text)
    }

    private fun pushMessage(speaker: Speaker, text: String, kind: MessageKind = MessageKind.TALK) {
        _state.value = _state.value.copy(
            messages = _state.value.messages + ChatMessage(msgId++, speaker, text, kind),
        )
    }

    private fun bumpMood(delta: Float) {
        _state.value = _state.value.copy(mood = _state.value.mood.shift(delta))
    }

    private fun emitSpeak(text: String) {
        _speak.tryEmit(text)
    }

    private fun recordTarget(target: ImprovementRequestTarget) {
        improveNotes[target.type.name] = ImprovementRequestNote(
            type = target.type,
            measureHint = target.measureHint,
            comment = target.type.feedback,
        )
        if (target.measureHint.isNotBlank()) focusAreas.add(target.measureHint)
    }

    override fun onCleared() {
        engine.stopListening()
    }

    private fun isComply(t: String) = listOf("直し", "はい", "すみ", "わかり", "了解", "やり").any { t.contains(it) }
    private fun isArgue(t: String) = listOf("なぜ", "違", "でも", "本当", "別の", "どうして", "?", "？").any { t.contains(it) }
    private fun wantsMenu(t: String) = listOf("メニュー", "おすすめ", "今日は何", "ギャップ").any { t.contains(it) }
    private fun wantsPlay(t: String) = listOf("弾い", "弾く", "やってみ", "練習").any { t.contains(it) }
    private fun wantsEnd(t: String) = listOf("終わり", "終了", "ここまで", "やめ").any { t.contains(it) }
    private fun isNext(t: String) = listOf("次", "進").any { t.contains(it) }
    private fun isRetry(t: String) = listOf("もう一度", "もう1度", "やり直", "再").any { t.contains(it) }
}
