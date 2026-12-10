package com.threatnexus.app.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.threatnexus.app.core.di.AppContainer
import com.threatnexus.app.domain.model.DashboardData
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class DashboardViewModel(container: AppContainer) : ViewModel() {
    val data: StateFlow<DashboardData?> = container.dashboardRepository
        .observeDashboard()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val profileName: String = container.authRepository.currentProfile()?.displayName ?: "Analyst"
}
