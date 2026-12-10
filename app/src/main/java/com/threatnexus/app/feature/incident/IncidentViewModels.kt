package com.threatnexus.app.feature.incident

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.threatnexus.app.core.di.AppContainer
import com.threatnexus.app.data.repo.EvidenceItem
import com.threatnexus.app.data.repo.IncidentPlaybooks
import com.threatnexus.app.domain.model.Incident
import com.threatnexus.app.domain.model.IncidentCategory
import com.threatnexus.app.domain.model.IncidentEvent
import com.threatnexus.app.domain.model.IncidentSeverity
import com.threatnexus.app.domain.model.IncidentStatus
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

class IncidentListViewModel(container: AppContainer) : ViewModel() {
    private val repository = container.incidentRepository

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _status = MutableStateFlow<IncidentStatus?>(null)
    val status: StateFlow<IncidentStatus?> = _status.asStateFlow()

    private val _severity = MutableStateFlow<IncidentSeverity?>(null)
    val severity: StateFlow<IncidentSeverity?> = _severity.asStateFlow()

    private val _category = MutableStateFlow<IncidentCategory?>(null)
    val category: StateFlow<IncidentCategory?> = _category.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    val incidents: StateFlow<List<Incident>> = combine(
        repository.observeIncidents(),
        _query,
        _status,
        _severity,
        _category,
    ) { incidents, query, status, severity, category ->
        incidents.filter { incident ->
            (status == null || incident.status == status) &&
                (severity == null || incident.severity == severity) &&
                (category == null || incident.category == category) &&
                (query.isBlank() || incident.title.contains(query, ignoreCase = true) ||
                    incident.description.contains(query, ignoreCase = true))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setQuery(value: String) {
        _query.value = value
    }

    fun setStatus(value: IncidentStatus?) {
        _status.value = value
    }

    fun setSeverity(value: IncidentSeverity?) {
        _severity.value = value
    }

    fun setCategory(value: IncidentCategory?) {
        _category.value = value
    }

    fun clearFilters() {
        _query.value = ""
        _status.value = null
        _severity.value = null
        _category.value = null
    }

    fun delete(incidentId: String) {
        viewModelScope.launch {
            repository.delete(incidentId).onFailure {
                _error.value = it.message ?: "Could not delete the incident."
            }
        }
    }

    fun clearError() {
        _error.value = null
    }
}

data class IncidentDetailUi(
    val incident: Incident? = null,
    val events: List<IncidentEvent> = emptyList(),
    val evidence: List<EvidenceItem> = emptyList(),
    val loading: Boolean = true,
    val busy: Boolean = false,
    val error: String? = null,
    val notice: String? = null,
)

private data class DetailMeta(
    val incident: Incident? = null,
    val loading: Boolean = true,
    val busy: Boolean = false,
    val error: String? = null,
    val notice: String? = null,
)

class IncidentDetailViewModel(
    container: AppContainer,
    private val incidentId: String,
) : ViewModel() {
    private val repository = container.incidentRepository
    private val evidenceRepository = container.evidenceRepository
    private val _meta = MutableStateFlow(DetailMeta())

    val deleted = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val shareRequests = MutableSharedFlow<Pair<File, String>>(extraBufferCapacity = 1)

    val ui: StateFlow<IncidentDetailUi> = combine(
        _meta,
        repository.observeEvents(incidentId),
        evidenceRepository.observeEvidence(incidentId),
    ) { meta, events, evidence ->
        IncidentDetailUi(
            incident = meta.incident,
            events = events,
            evidence = evidence,
            loading = meta.loading,
            busy = meta.busy,
            error = meta.error,
            notice = meta.notice,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        IncidentDetailUi(loading = true),
    )

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val incident = repository.getOwned(incidentId)
            _meta.value = if (incident == null) {
                _meta.value.copy(loading = false, error = "Incident not found or not owned by this account.")
            } else {
                _meta.value.copy(incident = incident, loading = false, error = null)
            }
        }
    }

    fun changeStatus(status: IncidentStatus) {
        if (_meta.value.busy) return
        _meta.value = _meta.value.copy(busy = true, error = null, notice = null)
        viewModelScope.launch {
            repository.changeStatus(incidentId, status)
                .onSuccess {
                    _meta.value = _meta.value.copy(
                        busy = false,
                        incident = repository.getOwned(incidentId),
                        notice = "Status updated to ${status.name}.",
                    )
                }
                .onFailure {
                    _meta.value = _meta.value.copy(
                        busy = false,
                        error = it.message ?: "Could not change the status.",
                    )
                }
        }
    }

    fun attachEvidence(uri: Uri, fileName: String, mimeType: String?) {
        if (_meta.value.busy) return
        _meta.value = _meta.value.copy(busy = true, error = null, notice = null)
        viewModelScope.launch {
            evidenceRepository.attach(incidentId, uri, fileName, mimeType)
                .onSuccess {
                    _meta.value = _meta.value.copy(
                        busy = false,
                        notice = "Evidence attached and hashed locally.",
                    )
                }
                .onFailure {
                    _meta.value = _meta.value.copy(
                        busy = false,
                        error = it.message ?: "Could not attach evidence.",
                    )
                }
        }
    }

    fun deleteEvidence(evidenceId: String) {
        viewModelScope.launch {
            evidenceRepository.deleteEvidence(evidenceId)
                .onSuccess {
                    _meta.value = _meta.value.copy(notice = "Evidence removed.")
                }
                .onFailure {
                    _meta.value = _meta.value.copy(error = it.message ?: "Could not remove evidence.")
                }
        }
    }

    fun shareEvidence(evidenceId: String) {
        viewModelScope.launch {
            val result = evidenceRepository.evidenceForShare(evidenceId)
            if (result == null) {
                _meta.value = _meta.value.copy(error = "The evidence file is unavailable.")
            } else {
                shareRequests.emit(result)
            }
        }
    }

    fun deleteIncident() {
        if (_meta.value.busy) return
        _meta.value = _meta.value.copy(busy = true)
        viewModelScope.launch {
            repository.delete(incidentId)
                .onSuccess { deleted.emit(Unit) }
                .onFailure {
                    _meta.value = _meta.value.copy(
                        busy = false,
                        error = it.message ?: "Could not delete the incident.",
                    )
                }
        }
    }

    fun clearError() {
        _meta.value = _meta.value.copy(error = null)
    }

    fun clearNotice() {
        _meta.value = _meta.value.copy(notice = null)
    }
}

data class IncidentEditUi(
    val title: String = "",
    val category: IncidentCategory = IncidentCategory.PHISHING,
    val severity: IncidentSeverity = IncidentSeverity.MEDIUM,
    val status: IncidentStatus = IncidentStatus.OPEN,
    val description: String = "",
    val recommendedResponse: String = "",
    val loading: Boolean = false,
    val saving: Boolean = false,
    val error: String? = null,
)

class IncidentEditViewModel(
    container: AppContainer,
    private val incidentId: String?,
) : ViewModel() {
    private val repository = container.incidentRepository
    private val _ui = MutableStateFlow(IncidentEditUi(loading = incidentId != null))
    val ui: StateFlow<IncidentEditUi> = _ui.asStateFlow()
    val saved = MutableSharedFlow<String>(extraBufferCapacity = 1)

    init {
        if (incidentId != null) load()
    }

    private fun load() {
        viewModelScope.launch {
            val incident = repository.getOwned(incidentId ?: return@launch)
            _ui.value = if (incident == null) {
                _ui.value.copy(loading = false, error = "Incident not found or not owned by this account.")
            } else {
                _ui.value.copy(
                    title = incident.title,
                    category = incident.category,
                    severity = incident.severity,
                    status = incident.status,
                    description = incident.description,
                    recommendedResponse = incident.recommendedResponse,
                    loading = false,
                )
            }
        }
    }

    fun setTitle(value: String) {
        _ui.value = _ui.value.copy(title = value, error = null)
    }

    fun setCategory(value: IncidentCategory) {
        _ui.value = _ui.value.copy(category = value, error = null)
    }

    fun setSeverity(value: IncidentSeverity) {
        _ui.value = _ui.value.copy(severity = value)
    }

    fun setStatus(value: IncidentStatus) {
        _ui.value = _ui.value.copy(status = value)
    }

    fun setDescription(value: String) {
        _ui.value = _ui.value.copy(description = value, error = null)
    }

    fun setRecommendedResponse(value: String) {
        _ui.value = _ui.value.copy(recommendedResponse = value, error = null)
    }

    fun applyPlaybook() {
        _ui.value = _ui.value.copy(
            recommendedResponse = IncidentPlaybooks.suggestedResponse(_ui.value.category),
            error = null,
        )
    }

    fun save() {
        val current = _ui.value
        if (current.saving) return
        if (current.title.trim().length < 3) {
            _ui.value = current.copy(error = "Title must be at least 3 characters.")
            return
        }
        _ui.value = current.copy(saving = true, error = null)
        viewModelScope.launch {
            val result = if (incidentId == null) {
                repository.create(
                    title = current.title,
                    category = current.category,
                    severity = current.severity,
                    description = current.description,
                    recommendedResponse = current.recommendedResponse,
                )
            } else {
                repository.update(
                    incidentId = incidentId,
                    title = current.title,
                    category = current.category,
                    severity = current.severity,
                    status = current.status,
                    description = current.description,
                    recommendedResponse = current.recommendedResponse,
                ).map { incidentId }
            }
            result
                .onSuccess { saved.emit(it) }
                .onFailure {
                    _ui.value = _ui.value.copy(
                        saving = false,
                        error = it.message ?: "Could not save the incident.",
                    )
                }
        }
    }

    fun clearError() {
        _ui.value = _ui.value.copy(error = null)
    }
}
