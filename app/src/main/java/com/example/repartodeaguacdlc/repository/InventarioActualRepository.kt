package com.example.repartodeaguacdlc.repository

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkRequest
import com.example.common.model.InventarioActualEntity
import com.example.common.model.InventarioActualFirestoreDto
import com.example.repartodeaguacdlc.data.InventarioActualDao
import com.example.repartodeaguacdlc.data.worker.SyncInventarioActualWorker
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class InventarioActualRepository(
    private val dao: InventarioActualDao,
    private val context: Context,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    fun scheduleSync() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val syncWorkRequest = OneTimeWorkRequestBuilder<SyncInventarioActualWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                WorkRequest.MIN_BACKOFF_MILLIS,
                TimeUnit.MILLISECONDS
            )
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            "SyncInventarioActualWorker",
            ExistingWorkPolicy.REPLACE,
            syncWorkRequest
        )
    }

    fun iniciarSincronizacionContinua(routeId: String) {
        if (routeId.isBlank()) return

        firestore.collection("inventario_actual")
            .whereEqualTo("routeId", routeId)
            .addSnapshotListener { snapshots, exception ->
                if (exception != null || snapshots == null) return@addSnapshotListener

                snapshots.documentChanges.forEach { change ->
                    val dto = try {
                        change.document.toObject(InventarioActualFirestoreDto::class.java)
                    } catch (e: Exception) {
                        null
                    }

                    dto?.let { itemDto ->
                        CoroutineScope(Dispatchers.IO).launch {
                            val entity = InventarioActualEntity(
                                id = itemDto.id,
                                routeId = itemDto.routeId,
                                productoId = itemDto.productoId,
                                productoNombre = itemDto.productoNombre,
                                cantidadDisponible = itemDto.cantidadDisponible,
                                isSynced = true,
                                ultimaActualizacion = itemDto.ultimaActualizacion
                            )
                            dao.insertInventario(entity)
                        }
                    }
                }
            }
    }

    suspend fun actualizarStock(routeId: String, productoId: String, productoNombre: String, delta: Int) {
        val id = "${routeId}_${productoId}"
        val existing = dao.getInventarioItem(routeId, productoId)
        val nuevaCantidad = maxOf(0, (existing?.cantidadDisponible ?: 0) + delta)

        val entity = InventarioActualEntity(
            id = id,
            routeId = routeId,
            productoId = productoId,
            productoNombre = productoNombre,
            cantidadDisponible = nuevaCantidad,
            isSynced = false,
            ultimaActualizacion = System.currentTimeMillis()
        )
        dao.insertInventario(entity)

        try {
            val dto = InventarioActualFirestoreDto(
                id = id,
                routeId = routeId,
                productoId = productoId,
                productoNombre = productoNombre,
                cantidadDisponible = nuevaCantidad,
                ultimaActualizacion = entity.ultimaActualizacion
            )
            firestore.collection("inventario_actual")
                .document(id)
                .set(dto)
                .addOnSuccessListener {
                    CoroutineScope(Dispatchers.IO).launch {
                        dao.markAsSynced(id)
                    }
                }
        } catch (e: Exception) {
            scheduleSync()
        }
    }

    fun getInventarioPorRuta(routeId: String): Flow<List<InventarioActualEntity>> =
        dao.getInventarioPorRuta(routeId)
}
