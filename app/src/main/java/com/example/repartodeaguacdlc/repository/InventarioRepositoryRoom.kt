package com.example.repartodeaguacdlc.repository

import android.content.Context
import com.example.common.model.MovimientoInventarioEntity
import com.example.repartodeaguacdlc.data.InventarioDao
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class InventarioRepositoryRoom(
    private val inventarioDao: InventarioDao,
    private val context: Context,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    fun getMovimientosPorRuta(routeId: String): Flow<List<MovimientoInventarioEntity>> {
        return inventarioDao.getMovimientosPorRuta(routeId)
    }

    fun getMovimientosPendientes(routeId: String): Flow<List<MovimientoInventarioEntity>> {
        return inventarioDao.getMovimientosPendientes(routeId)
    }

    suspend fun actualizarEstadoMovimiento(id: String, nuevoEstado: String) {
        inventarioDao.actualizarEstadoMovimiento(id, nuevoEstado)
        try {
            firestore.collection("movimientos_inventario")
                .document(id)
                .update("estado", nuevoEstado, "ultimaActualizacion", System.currentTimeMillis())
                .addOnSuccessListener {
                    CoroutineScope(Dispatchers.IO).launch {
                        inventarioDao.markAsSynced(id)
                    }
                }
        } catch (e: Exception) {
            // Offline fallback
        }
    }

    fun iniciarSincronizacionContinua(routeId: String) {
        if (routeId.isBlank()) return
        firestore.collection("movimientos_inventario")
            .whereEqualTo("routeId", routeId)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                snapshot.documentChanges.forEach { change ->
                    val movimiento = try {
                        change.document.toObject(MovimientoInventarioEntity::class.java)
                    } catch (e: Exception) {
                        null
                    }
                    movimiento?.let { mov ->
                        CoroutineScope(Dispatchers.IO).launch {
                            inventarioDao.insertMovimiento(mov.copy(isSynced = true))
                        }
                    }
                }
            }
    }
}
