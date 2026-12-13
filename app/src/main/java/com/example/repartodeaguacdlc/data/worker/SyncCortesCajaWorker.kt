package com.example.repartodeaguacdlc.data.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.common.model.CorteCajaFirestoreDto
import com.example.repartodeaguacdlc.data.AppDatabase
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class SyncCortesCajaWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {
    override suspend fun doWork(): Result {
        val database = AppDatabase.getDatabase(applicationContext)
        val corteDao = database.corteCajaDao()
        val firestore = FirebaseFirestore.getInstance()

        val unsyncedCortes = corteDao.getUnsyncedCortes()
        if (unsyncedCortes.isEmpty()) return Result.success()

        return try {
            for (corte in unsyncedCortes) {
                val dto = CorteCajaFirestoreDto(
                    id = corte.id,
                    routeId = corte.routeId,
                    fechaCorte = corte.fechaCorte,
                    efectivoVentas = corte.efectivoVentas,
                    abonosEfectivo = corte.abonosEfectivo,
                    totalGastos = corte.totalGastos,
                    efectivoTotal = corte.efectivoTotal,
                    ventasCredito = corte.ventasCredito,
                    totalTransacciones = corte.totalTransacciones,
                    estado = corte.estado,
                    ultimaActualizacion = corte.ultimaActualizacion
                )

                firestore.collection("cortes_caja")
                    .document(corte.id)
                    .set(dto)
                    .await()

                // Marcamos el corte como sincronizado en Room
                corteDao.markCorteAsSynced(corte.id)
            }
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
