package com.example.repartodeaguacdlc.repository

import com.example.repartodeaguacdlc.data.AppDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class SyncStatusRepository(
    private val database: AppDatabase,
    private val ventasRepository: VentasRepositoryRoom,
    private val clientesRepository: ClientesRepositoryRoom,
    private val abonosRepository: AbonosRepositoryRoom,
    private val corteCajaRepository: CorteCajaRepository,
    private val gastoRutaRepository: GastoRutaRepository,
    private val inventarioActualRepository: InventarioActualRepository
) {
    val totalPendingCount: Flow<Int> = combine(
        database.ventasDao().getPendingCount(),
        database.clientesDao().getPendingCount(),
        database.abonosDao().getPendingCount(),
        database.corteCajaDao().getPendingCount(),
        database.gastoRutaDao().getPendingCount(),
        database.inventarioActualDao().getPendingCount()
    ) { counts: Array<Int> ->
        counts.sum()
    }

    fun triggerManualSync() {
        ventasRepository.scheduleSync()
        clientesRepository.scheduleSync()
        abonosRepository.scheduleSync()
        corteCajaRepository.scheduleSync()
        gastoRutaRepository.scheduleSync()
        inventarioActualRepository.scheduleSync()
    }
}
