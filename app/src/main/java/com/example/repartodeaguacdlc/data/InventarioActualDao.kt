package com.example.repartodeaguacdlc.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.common.model.InventarioActualEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface InventarioActualDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInventario(inventario: InventarioActualEntity)

    @Query("SELECT * FROM inventario_actual WHERE routeId = :routeId")
    fun getInventarioPorRuta(routeId: String): Flow<List<InventarioActualEntity>>

    @Query("SELECT * FROM inventario_actual WHERE routeId = :routeId AND productoId = :productoId")
    suspend fun getInventarioItem(routeId: String, productoId: String): InventarioActualEntity?

    @Query("SELECT * FROM inventario_actual WHERE isSynced = 0")
    suspend fun getUnsyncedInventario(): List<InventarioActualEntity>

    @Query("SELECT COUNT(*) FROM inventario_actual WHERE isSynced = 0")
    fun getPendingCount(): Flow<Int>

    @Query("UPDATE inventario_actual SET isSynced = 1 WHERE id = :id")
    suspend fun markAsSynced(id: String)
}
