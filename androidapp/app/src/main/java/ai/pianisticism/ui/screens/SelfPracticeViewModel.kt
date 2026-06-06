package ai.pianisticism.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ai.pianisticism.data.AppGraph
import ai.pianisticism.domain.Evaluation
import ai.pianisticism.domain.PracticeContext
import ai.pianisticism.domain.PracticeSession
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDateTime

data class SelfPracticeUiState(
    val available: Boolean = true,
    val pieceTitle: String = "",
    val practicing: Boolean = false,
    val elapsedSec: Int = 0,
    val taps: Int = 0,
    val finished: Boolean = false,
    val result: Evaluation? = null,
    val note: String = "",
)

/** 先生なしの自主練習。経過時間と「弾いた量」を記録し、終了時に簡易フィードバック。 */
class SelfPracticeViewModel : ViewModel() {
    private val repo = AppGraph.repository
    private val engine = AppGraph.diagnosisEngine

    private val _state = MutableStateFlow(
        SelfPracticeUiState(
            available = repo.goal.value != null,
            pieceTitle = repo.goal.value?.piece?.title ?: "",
        )
    )
    val state: StateFlow<SelfPracticeUiState> = _state.asStateFlow()

    private var ticker: Job? = null

    fun start() {
        if (_state.value.practicing || !_state.value.available) return
        _state.value = _state.value.copy(practicing = true, finished = false, result = null)
        ticker = viewModelScope.launch {
            while (_state.value.practicing) {
                delay(1000)
                _state.value = _state.value.copy(elapsedSec = _state.value.elapsedSec + 1)
            }
        }
    }

    fun tap() {
        if (_state.value.practicing) _state.value = _state.value.copy(taps = _state.value.taps + 1)
    }

    fun finish() {
        if (!_state.value.practicing) return
        ticker?.cancel()
        val goal = repo.goal.value
        _state.value = _state.value.copy(practicing = false)
        if (goal == null) {
            _state.value = _state.value.copy(finished = true)
            return
        }
        val prof = repo.currentProficiency()?.overall ?: 0.3f
        val ctx = PracticeContext(goal.piece, null, goal.teacherStyle, attempt = 1, priorProficiency = prof)
        val eval = engine.diagnose(durationSec = _state.value.elapsedSec.coerceAtLeast(5), context = ctx)
        val minutes = (_state.value.elapsedSec / 60).coerceAtLeast(1)
        val note = eval.topTarget?.let { "気になった点: ${it.type.displayName}" } ?: "崩れは目立ちませんでした"
        repo.addPracticeSession(
            PracticeSession(
                at = LocalDateTime.now(),
                minutes = minutes,
                score = eval.score,
                note = note,
            )
        )
        _state.value = _state.value.copy(finished = true, result = eval, note = note)
    }

    override fun onCleared() {
        ticker?.cancel()
    }
}
