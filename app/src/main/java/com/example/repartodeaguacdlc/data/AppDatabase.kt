package com.example.repartodeaguacdlc.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.common.model.AbonoEntity
import com.example.common.model.Clientes
import com.example.common.model.CorteCajaEntity
import com.example.common.model.GastoRutaEntity
import com.example.common.model.InventarioActualEntity
import com.example.common.model.MovimientoInventarioEntity
import kotlin.concurrent.Volatile
import com.example.common.model.Productos
import com.example.common.model.VentaEntity
import com.example.common.model.DetalleVentaEntity

@Database(
    entities = [
        Clientes::class,
        Productos::class,
        VentaEntity::class,
        DetalleVentaEntity::class,
        AbonoEntity::class,
        CorteCajaEntity::class,
        MovimientoInventarioEntity::class,
        GastoRutaEntity::class,
        InventarioActualEntity::class
    ],
    version = 20,
    exportSchema = false
)

abstract class AppDatabase: RoomDatabase() {
    abstract fun clientesDao(): ClientesDao
    abstract fun productosDao(): ProductosDao
    abstract fun ventasDao(): VentasDao

    abstract fun abonosDao(): AbonosDao
    abstract fun corteCajaDao(): CorteCajaDao
    abstract fun inventarioDao(): InventarioDao
    abstract fun gastoRutaDao(): GastoRutaDao
    abstract fun inventarioActualDao(): InventarioActualDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "app_database"
                )
                    .fallbackToDestructiveMigration(true)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
