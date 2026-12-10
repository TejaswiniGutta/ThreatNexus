package com.threatnexus.app.feature.score

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.threatnexus.app.core.di.AppContainer
import com.threatnexus.app.domain.model.ControlStatus
import com.threatnexus.app.domain.model.SafetyScore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ScoreUi(
    val score: SafetyScore? = null,
    val controls: Map<String, ControlStatus> = emptyMap(),
    val busyControl: String? = null,
    val error: String? = null,
)

class ScoreViewModel(container: AppContainer) : ViewModel() {
    private val repository = container.scoreRepository
    private val _busyControl = MutableStateFlow<String?>(null)
    private val _error = MutableStateFlow<String?>(null)

    val ui: StateFlow<ScoreUi> = combine(
        repository.observeScore(),
        repository.observeControls(),
        _busyControl,
        _error,
    ) { score, controls, busyControl, error ->
        ScoreUi(score, controls, busyControl, error)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ScoreUi())

    fun setControl(key: String, status: ControlStatus) {
        if (_busyControl.value != null) return
        _busyControl.value = key
        _error.value = null
        viewModelScope.launch {
            repository.setControl(key, status)
                .onFailure { _error.value = it.message ?: "Could not save the control." }
            _busyControl.value = null
        }
    }

    fun clearError() {
        _error.value = null
    }
}
