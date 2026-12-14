package com.example.repartodeaguacdlc.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.common.model.CorteCajaEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CorteCajaDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCorte(corte: CorteCajaEntity)

    @Query("SELECT * FROM cortes_caja WHERE isSynced = 0")
    suspend fun getUnsyncedCortes(): List<CorteCajaEntity>

    @Query("SELECT COUNT(*) FROM cortes_caja WHERE isSynced = 0")
    fun getPendingCount(): Flow<Int>

    @Query("UPDATE cortes_caja SET isSynced = 1 WHERE id = :id")
    suspend fun markCorteAsSynced(id: String)

    @Query("SELECT * FROM cortes_caja WHERE routeId = :routeId ORDER BY fechaCorte DESC")
    fun getCortesPorRuta(routeId: String): Flow<List<CorteCajaEntity>>
}
