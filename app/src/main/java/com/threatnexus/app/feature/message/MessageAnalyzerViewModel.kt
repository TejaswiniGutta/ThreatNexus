package com.threatnexus.app.feature.message

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.threatnexus.app.core.di.AppContainer
import com.threatnexus.app.data.repo.ScanOutcome
import com.threatnexus.app.domain.model.ScanRecord
import com.threatnexus.app.domain.model.Verdict
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MessageUiState(
    val loading: Boolean = false,
    val outcome: ScanOutcome? = null,
    val selectedScan: ScanRecord? = null,
    val error: String? = null,
)

class MessageAnalyzerViewModel(container: AppContainer) : ViewModel() {
    private val repository = container.scanRepository

    private val _ui = MutableStateFlow(MessageUiState())
    val ui: StateFlow<MessageUiState> = _ui.asStateFlow()

    private val _filter = MutableStateFlow<Verdict?>(null)
    val filter: StateFlow<Verdict?> = _filter.asStateFlow()

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    val history: StateFlow<List<ScanRecord>> = combine(
        repository.observeScans(),
        _filter,
        _query,
    ) { scans, filter, query ->
        scans.asSequence()
            .filter { it.type.name == "MESSAGE" }
            .filter { filter == null || it.verdict == filter }
            .filter { query.isBlank() || it.inputPreview.contains(query, ignoreCase = true) }
            .toList()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setQuery(value: String) {
        _query.value = value
    }

    fun setFilter(value: Verdict?) {
        _filter.value = value
    }

    fun analyze(raw: String, storeRedactedPreview: Boolean) {
        if (_ui.value.loading) return
        if (raw.isBlank()) {
            _ui.value = _ui.value.copy(error = "Paste a message to analyze.")
            return
        }
        _ui.value = MessageUiState(loading = true)
        viewModelScope.launch {
            repository.analyzeMessage(raw, storeRedactedPreview)
                .onSuccess { outcome -> _ui.value = MessageUiState(outcome = outcome) }
                .onFailure { _ui.value = MessageUiState(error = it.message ?: "Analysis failed.") }
        }
    }

    fun openScan(scanId: String) {
        viewModelScope.launch {
            val record = repository.getScanWithFindings(scanId)
            if (record != null) _ui.value = _ui.value.copy(selectedScan = record)
        }
    }

    fun dismissScan() {
        _ui.value = _ui.value.copy(selectedScan = null)
    }

    fun clearResult() {
        _ui.value = _ui.value.copy(outcome = null, error = null)
    }

    fun clearError() {
        _ui.value = _ui.value.copy(error = null)
    }

    fun deleteScan(scanId: String) {
        viewModelScope.launch {
            repository.deleteScan(scanId)
            if (_ui.value.outcome?.scanId == scanId) {
                _ui.value = _ui.value.copy(outcome = null)
            }
        }
    }
}
