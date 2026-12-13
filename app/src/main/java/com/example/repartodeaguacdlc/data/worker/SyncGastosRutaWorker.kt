package com.example.repartodeaguacdlc.data.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.common.model.GastoRutaFirestoreDto
import com.example.repartodeaguacdlc.data.AppDatabase
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class SyncGastosRutaWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {
    override suspend fun doWork(): Result {
        val database = AppDatabase.getDatabase(applicationContext)
        val gastoDao = database.gastoRutaDao()
        val firestore = FirebaseFirestore.getInstance()

        val unsyncedGastos = gastoDao.getUnsyncedGastos()
        if (unsyncedGastos.isEmpty()) return Result.success()

        return try {
            for (gasto in unsyncedGastos) {
                val dto = GastoRutaFirestoreDto(
                    id = gasto.id,
                    routeId = gasto.routeId,
                    repartidorNombre = gasto.repartidorNombre,
                    concepto = gasto.concepto,
                    monto = gasto.monto,
                    tieneComprobante = gasto.tieneComprobante,
                    fecha = gasto.fecha,
                    ultimaActualizacion = gasto.ultimaActualizacion
                )

                firestore.collection("gastos_ruta")
                    .document(gasto.id)
                    .set(dto)
                    .await()

                gastoDao.markGastoAsSynced(gasto.id)
            }
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
