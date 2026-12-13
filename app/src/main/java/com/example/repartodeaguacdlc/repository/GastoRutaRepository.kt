package com.example.repartodeaguacdlc.repository

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkRequest
import com.example.common.model.GastoRutaEntity
import com.example.common.model.GastoRutaFirestoreDto
import com.example.repartodeaguacdlc.data.GastoRutaDao
import com.example.repartodeaguacdlc.data.worker.SyncGastosRutaWorker
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class GastoRutaRepository(
    private val gastoRutaDao: GastoRutaDao,
    private val context: Context,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    fun scheduleSync() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val syncWorkRequest = OneTimeWorkRequestBuilder<SyncGastosRutaWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                WorkRequest.MIN_BACKOFF_MILLIS,
                TimeUnit.MILLISECONDS
            )
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            "SyncGastosRutaWorker",
            ExistingWorkPolicy.REPLACE,
            syncWorkRequest
        )
    }

    fun iniciarSincronizacionContinua(routeId: String) {
        if (routeId.isBlank()) return

        firestore.collection("gastos_ruta")
            .whereEqualTo("routeId", routeId)
            .addSnapshotListener { snapshots, exception ->
                if (exception != null || snapshots == null) return@addSnapshotListener

                snapshots.documentChanges.forEach { change ->
                    val dto = try {
                        change.document.toObject(GastoRutaFirestoreDto::class.java)
                    } catch (e: Exception) {
                        null
                    }

                    dto?.let { gastoDto ->
                        CoroutineScope(Dispatchers.IO).launch {
                            val entity = GastoRutaEntity(
                                id = gastoDto.id,
                                routeId = gastoDto.routeId,
                                repartidorNombre = gastoDto.repartidorNombre,
                                concepto = gastoDto.concepto,
                                monto = gastoDto.monto,
                                tieneComprobante = gastoDto.tieneComprobante,
                                fecha = gastoDto.fecha,
                                isSynced = true,
                                ultimaActualizacion = gastoDto.ultimaActualizacion
                            )
                            gastoRutaDao.insertGasto(entity)
                        }
                    }
                }
            }
    }

    suspend fun guardarGasto(gasto: GastoRutaEntity) {
        gastoRutaDao.insertGasto(gasto)
        scheduleSync()
    }

    fun getGastosHoy(routeId: String, inicioDia: Long) = gastoRutaDao.getGastosHoy(routeId, inicioDia)
    fun getTotalGastosHoy(routeId: String, inicioDia: Long) = gastoRutaDao.getTotalGastosHoy(routeId, inicioDia)
}
