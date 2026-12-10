package com.threatnexus.app.feature.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.threatnexus.app.core.di.AppContainer
import com.threatnexus.app.domain.model.ReportData
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

data class ReportsUi(
    val report: ReportData? = null,
    val loading: Boolean = false,
    val busy: String? = null,
    val error: String? = null,
    val notice: String? = null,
)

class ReportsViewModel(container: AppContainer) : ViewModel() {
    private val repository = container.reportRepository

    private val _ui = MutableStateFlow(ReportsUi())
    val ui: StateFlow<ReportsUi> = _ui.asStateFlow()

    /** Emits report files that the UI should hand to the system share sheet. */
    val shareRequests = MutableSharedFlow<Pair<File, String>>(extraBufferCapacity = 1)

    init {
        load()
    }

    fun load() {
        if (_ui.value.loading) return
        _ui.value = _ui.value.copy(loading = true, error = null, notice = null)
        viewModelScope.launch {
            runCatching { repository.buildReport() }
                .onSuccess { report ->
                    _ui.value = _ui.value.copy(report = report, loading = false)
                }
                .onFailure {
                    _ui.value = _ui.value.copy(
                        loading = false,
                        error = it.message ?: "Could not build the report.",
                    )
                }
        }
    }

    fun downloadCsv() = download("csv")

    fun downloadHtml() = download("html")

    private fun download(format: String) {
        if (_ui.value.busy != null) return
        _ui.value = _ui.value.copy(busy = format, error = null, notice = null)
        viewModelScope.launch {
            val report = _ui.value.report ?: runCatching { repository.buildReport() }.getOrElse {
                _ui.value = _ui.value.copy(busy = null, error = it.message ?: "Could not build the report.")
                return@launch
            }
            val result = if (format == "csv") repository.downloadCsv(report) else repository.downloadHtml(report)
            _ui.value = _ui.value.copy(report = report, busy = null)
            result
                .onSuccess {
                    _ui.value = _ui.value.copy(
                        notice = "Saved to Downloads/ThreatNexus as ${format.uppercase()}.",
                    )
                }
                .onFailure {
                    _ui.value = _ui.value.copy(
                        error = it.message ?: "Could not save the report.",
                    )
                }
        }
    }

    fun shareCsv() = share("csv")

    fun shareHtml() = share("html")

    private fun share(format: String) {
        if (_ui.value.busy != null) return
        _ui.value = _ui.value.copy(busy = "share-$format", error = null, notice = null)
        viewModelScope.launch {
            val report = _ui.value.report ?: runCatching { repository.buildReport() }.getOrElse {
                _ui.value = _ui.value.copy(busy = null, error = it.message ?: "Could not build the report.")
                return@launch
            }
            runCatching {
                if (format == "csv") repository.createCsv(report) else repository.createHtml(report)
            }.onSuccess { artifact ->
                _ui.value = _ui.value.copy(report = report, busy = null)
                shareRequests.emit(artifact.file to artifact.mimeType)
            }.onFailure {
                _ui.value = _ui.value.copy(
                    report = report,
                    busy = null,
                    error = it.message ?: "Could not prepare the report for sharing.",
                )
            }
        }
    }

    fun clearMessages() {
        _ui.value = _ui.value.copy(error = null, notice = null)
    }
}
