package com.example.repartodeaguacdlc.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.common.util.NetworkObserver
import com.example.repartodeaguacdlc.repository.SyncStatusRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class SyncUiState(
    val isOnline: Boolean = true,
    val pendingCount: Int = 0,
    val isSyncing: Boolean = false
)

class SyncStateViewModel(
    application: Application,
    private val syncStatusRepository: SyncStatusRepository
) : AndroidViewModel(application) {

    private val networkObserver = NetworkObserver(application)
    private val workManager = WorkManager.getInstance(application)

    private val isSyncingFlow = combine(
        combine(
            workManager.getWorkInfosForUniqueWorkFlow("SyncVentasWorker"),
            workManager.getWorkInfosForUniqueWorkFlow("SyncClientesWorker"),
            workManager.getWorkInfosForUniqueWorkFlow("SyncAbonosWorker")
        ) { a, b, c -> a + b + c },
        combine(
            workManager.getWorkInfosForUniqueWorkFlow("SyncCortesCajaWorker"),
            workManager.getWorkInfosForUniqueWorkFlow("SyncGastosRutaWorker"),
            workManager.getWorkInfosForUniqueWorkFlow("SyncInventarioActualWorker")
        ) { d, e, f -> d + e + f }
    ) { list1, list2 ->
        (list1 + list2).any { it.state == WorkInfo.State.RUNNING }
    }

    val syncState: StateFlow<SyncUiState> = combine(
        networkObserver.isOnline,
        syncStatusRepository.totalPendingCount,
        isSyncingFlow
    ) { isOnline, pendingCount, isSyncing ->
        SyncUiState(
            isOnline = isOnline,
            pendingCount = pendingCount,
            isSyncing = isSyncing
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SyncUiState()
    )

    fun forzarSincronizacion() {
        syncStatusRepository.triggerManualSync()
    }
}

class SyncStateViewModelFactory(
    private val application: Application,
    private val syncStatusRepository: SyncStatusRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SyncStateViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return SyncStateViewModel(application, syncStatusRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
