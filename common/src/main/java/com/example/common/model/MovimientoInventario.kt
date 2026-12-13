package com.example.common.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "movimientos_inventario")
data class MovimientoInventarioEntity(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val routeId: String = "",
    val tipo: String = "CARGA_INICIAL", // CARGA_INICIAL, RECARGA, MERMA, CUADRE_CIERRE
    val estado: String = "PENDIENTE", // PENDIENTE, APROBADO, RECHAZADO
    val productoId: String = "",
    val productoNombre: String = "",
    val cantidad: Int = 0,
    val motivo: String = "",
    val fecha: Long = System.currentTimeMillis(),
    val isSynced: Boolean = false,
    val ultimaActualizacion: Long = System.currentTimeMillis()
)
