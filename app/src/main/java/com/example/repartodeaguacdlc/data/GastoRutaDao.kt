package com.example.repartodeaguacdlc.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.common.model.GastoRutaEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GastoRutaDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGasto(gasto: GastoRutaEntity)

    @Query("SELECT * FROM gastos_ruta WHERE routeId = :routeId AND fecha >= :inicioDia ORDER BY fecha DESC")
    fun getGastosHoy(routeId: String, inicioDia: Long): Flow<List<GastoRutaEntity>>

    @Query("SELECT COALESCE(SUM(monto), 0.0) FROM gastos_ruta WHERE routeId = :routeId AND fecha >= :inicioDia")
    fun getTotalGastosHoy(routeId: String, inicioDia: Long): Flow<Double>

    @Query("SELECT * FROM gastos_ruta WHERE isSynced = 0")
    suspend fun getUnsyncedGastos(): List<GastoRutaEntity>

    @Query("SELECT COUNT(*) FROM gastos_ruta WHERE isSynced = 0")
    fun getPendingCount(): Flow<Int>

    @Query("UPDATE gastos_ruta SET isSynced = 1 WHERE id = :id")
    suspend fun markGastoAsSynced(id: String)
}
