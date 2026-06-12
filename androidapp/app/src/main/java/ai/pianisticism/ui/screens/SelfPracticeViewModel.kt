package ai.pianisticism.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ai.pianisticism.data.AppGraph
import ai.pianisticism.domain.ImprovementRequestTarget
import ai.pianisticism.domain.PracticeContext
import ai.pianisticism.domain.PracticeJournalInput
import ai.pianisticism.domain.PracticeKind
import ai.pianisticism.domain.PracticeSession
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDateTime

/** 自主練習の進行段階。終了時に「練習日誌」を自動生成し、軽く確認・編集して保存する。 */
enum class SelfPracticePhase { IDLE, PRACTICING, REVIEW, SAVED }

data class SelfPracticeUiState(
    val available: Boolean = true,
    val pieceTitle: String = "",
    val phase: SelfPracticePhase = SelfPracticePhase.IDLE,
    val elapsedSec: Int = 0,
    val taps: Int = 0,
    /** 自主練習で選べる練習方法。 */
    val selectedMethods: Set<PracticeKind> = emptySet(),
    // ---- レビュー（自動生成された練習日誌）----
    val journal: String = "",
    val observed: List<ImprovementRequestTarget> = emptyList(),
    val selfNote: String = "",
    val wantsCheck: String = "",
    val score: Int = 0,
) {
    companion object {
        /** 自主練習で提示する練習方法の候補。 */
        val methodChoices = listOf(
            PracticeKind.THROUGH_PLAY,
            PracticeKind.SECTION_LOOP,
            PracticeKind.HAND_SEPARATE,
            PracticeKind.SLOW_TEMPO,
            PracticeKind.RHYTHM_VARIATION,
            PracticeKind.BASICS,
        )
    }
}

/**
 * 先生なしの自主練習。AI は常時監視・叱責せず、終了時に**練習日誌を自動整理**する書記に徹する。
 * 生徒は本人メモ・見てほしい箇所を軽く追記して保存。レッスン側がこの日誌を文脈に使う。
 */
class SelfPracticeViewModel : ViewModel() {
    private val repo = AppGraph.repository
    private val engine = AppGraph.diagnosisEngine
    private val journalWriter = AppGraph.journalWriter

    private val _state = MutableStateFlow(
        SelfPracticeUiState(
            available = repo.goal.value != null,
            pieceTitle = repo.goal.value?.piece?.title ?: "",
        )
    )
    val state: StateFlow<SelfPracticeUiState> = _state.asStateFlow()

    private var ticker: Job? = null

    fun toggleMethod(kind: PracticeKind) {
        val cur = _state.value.selectedMethods
        _state.value = _state.value.copy(
            selectedMethods = if (kind in cur) cur - kind else cur + kind,
        )
    }

    fun start() {
        if (_state.value.phase != SelfPracticePhase.IDLE || !_state.value.available) return
        _state.value = _state.value.copy(phase = SelfPracticePhase.PRACTICING)
        // 練習中はマイクで聴き続け、終了時に直近の演奏を解析する
        engine.startListening()
        ticker = viewModelScope.launch {
            while (_state.value.phase == SelfPracticePhase.PRACTICING) {
                delay(1000)
                _state.value = _state.value.copy(elapsedSec = _state.value.elapsedSec + 1)
            }
        }
    }

    fun tap() {
        if (_state.value.phase == SelfPracticePhase.PRACTICING) {
            _state.value = _state.value.copy(taps = _state.value.taps + 1)
        }
    }

    /** 練習を終え、AI が練習日誌の下書きを生成する（レビュー段階へ）。 */
    fun finish() {
        if (_state.value.phase != SelfPracticePhase.PRACTICING) return
        ticker?.cancel()
        val goal = repo.goal.value
        val minutes = (_state.value.elapsedSec / 60).coerceAtLeast(1)
        if (goal == null) {
            engine.stopListening()
            _state.value = _state.value.copy(phase = SelfPracticePhase.REVIEW)
            return
        }
        val prof = repo.currentProficiency()?.overall ?: 0.3f
        val ctx = PracticeContext(goal.piece, null, goal.teacherStyle, attempt = 1, priorProficiency = prof)
        val eval = engine.diagnose(durationSec = _state.value.elapsedSec.coerceAtLeast(5), context = ctx)
        engine.stopListening()
        val methods = _state.value.selectedMethods.toList()
        val draft = journalWriter.write(
            PracticeJournalInput(goal.piece.title, minutes, methods, eval.targets)
        )
        _state.value = _state.value.copy(
            phase = SelfPracticePhase.REVIEW,
            journal = draft.journal,
            observed = eval.targets,
            wantsCheck = draft.suggestedWantsCheck,
            score = eval.score,
        )
    }

    /** AI生成日誌の微修正（任意）。事前に本文が入っているので空欄入力にはならない。 */
    fun updateJournal(text: String) {
        _state.value = _state.value.copy(journal = text)
    }

    /** 気になった点をタップして「見てほしい箇所」に指定/解除（手入力なし）。 */
    fun toggleWantsCheck(label: String) {
        _state.value = _state.value.copy(
            wantsCheck = if (_state.value.wantsCheck == label) "" else label,
        )
    }

    /** 音声メモ（任意）。認識結果を追記する。 */
    fun addVoiceMemo(text: String) {
        val cur = _state.value.selfNote
        _state.value = _state.value.copy(
            selfNote = if (cur.isBlank()) text else "$cur $text",
        )
    }

    fun clearVoiceMemo() {
        _state.value = _state.value.copy(selfNote = "")
    }

    /** 練習日誌を確定して記録する。 */
    fun save() {
        if (_state.value.phase != SelfPracticePhase.REVIEW) return
        val s = _state.value
        val minutes = (s.elapsedSec / 60).coerceAtLeast(1)
        repo.addPracticeSession(
            PracticeSession(
                at = LocalDateTime.now(),
                pieceTitle = s.pieceTitle,
                minutes = minutes,
                methods = s.selectedMethods.toList(),
                observed = s.observed,
                journal = s.journal,
                selfNote = s.selfNote,
                wantsCheck = s.wantsCheck.trim(),
                score = s.score,
            )
        )
        _state.value = s.copy(phase = SelfPracticePhase.SAVED)
    }

    override fun onCleared() {
        ticker?.cancel()
        engine.stopListening()
    }
}
