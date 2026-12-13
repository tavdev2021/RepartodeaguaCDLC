package com.example.repartodeaguacdlc.data.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.common.model.InventarioActualFirestoreDto
import com.example.repartodeaguacdlc.data.AppDatabase
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class SyncInventarioActualWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {
    override suspend fun doWork(): Result {
        val database = AppDatabase.getDatabase(applicationContext)
        val dao = database.inventarioActualDao()
        val firestore = FirebaseFirestore.getInstance()

        val unsynced = dao.getUnsyncedInventario()
        if (unsynced.isEmpty()) return Result.success()

        return try {
            for (item in unsynced) {
                val dto = InventarioActualFirestoreDto(
                    id = item.id,
                    routeId = item.routeId,
                    productoId = item.productoId,
                    productoNombre = item.productoNombre,
                    cantidadDisponible = item.cantidadDisponible,
                    ultimaActualizacion = item.ultimaActualizacion
                )

                firestore.collection("inventario_actual")
                    .document(item.id)
                    .set(dto)
                    .await()

                dao.markAsSynced(item.id)
            }
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
