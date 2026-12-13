package com.example.common.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "gastos_ruta")
data class GastoRutaEntity(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val routeId: String = "",
    val repartidorNombre: String = "",
    val concepto: String = "",
    val monto: Double = 0.0,
    val tieneComprobante: Boolean = true,
    val fecha: Long = System.currentTimeMillis(),
    val isSynced: Boolean = false,
    val ultimaActualizacion: Long = System.currentTimeMillis()
)

data class GastoRutaFirestoreDto(
    val id: String = "",
    val routeId: String = "",
    val repartidorNombre: String = "",
    val concepto: String = "",
    val monto: Double = 0.0,
    val tieneComprobante: Boolean = true,
    val fecha: Long = 0L,
    val ultimaActualizacion: Long = 0L
)
