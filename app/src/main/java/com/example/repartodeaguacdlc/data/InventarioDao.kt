package com.example.repartodeaguacdlc.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.common.model.MovimientoInventarioEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface InventarioDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMovimiento(movimiento: MovimientoInventarioEntity)

    @Query("SELECT * FROM movimientos_inventario WHERE routeId = :routeId ORDER BY fecha DESC")
    fun getMovimientosPorRuta(routeId: String): Flow<List<MovimientoInventarioEntity>>

    @Query("SELECT * FROM movimientos_inventario WHERE routeId = :routeId AND estado = 'PENDIENTE'")
    fun getMovimientosPendientes(routeId: String): Flow<List<MovimientoInventarioEntity>>

    @Query("UPDATE movimientos_inventario SET estado = :nuevoEstado, isSynced = 0, ultimaActualizacion = :timestamp WHERE id = :id")
    suspend fun actualizarEstadoMovimiento(id: String, nuevoEstado: String, timestamp: Long = System.currentTimeMillis())

    @Query("SELECT * FROM movimientos_inventario WHERE isSynced = 0")
    suspend fun getUnsyncedMovimientos(): List<MovimientoInventarioEntity>

    @Query("UPDATE movimientos_inventario SET isSynced = 1 WHERE id = :id")
    suspend fun markAsSynced(id: String)
}
