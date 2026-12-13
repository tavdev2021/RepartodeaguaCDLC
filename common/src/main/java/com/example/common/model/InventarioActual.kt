package com.example.common.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "inventario_actual")
data class InventarioActualEntity(
    @PrimaryKey
    val id: String = "",
    val routeId: String = "",
    val productoId: String = "",
    val productoNombre: String = "",
    val cantidadDisponible: Int = 0,
    val isSynced: Boolean = false,
    val ultimaActualizacion: Long = System.currentTimeMillis()
)

data class InventarioActualFirestoreDto(
    val id: String = "",
    val routeId: String = "",
    val productoId: String = "",
    val productoNombre: String = "",
    val cantidadDisponible: Int = 0,
    val ultimaActualizacion: Long = 0L
)
