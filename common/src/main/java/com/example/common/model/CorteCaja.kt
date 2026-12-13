package com.example.common.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "cortes_caja")
data class CorteCajaEntity(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val routeId: String = "",
    val fechaCorte: Long = System.currentTimeMillis(),
    val efectivoVentas: Double = 0.0,
    val abonosEfectivo: Double = 0.0,
    val totalGastos: Double = 0.0,
    val efectivoTotal: Double = 0.0,
    val ventasCredito: Double = 0.0,
    val totalTransacciones: Int = 0,
    val estado: String = "PENDIENTE", // PENDIENTE, APROBADO, RECHAZADO
    val isSynced: Boolean = false,
    val ultimaActualizacion: Long = System.currentTimeMillis()
)

data class CorteCajaFirestoreDto(
    val id: String = "",
    val routeId: String = "",
    val fechaCorte: Long = 0L,
    val efectivoVentas: Double = 0.0,
    val abonosEfectivo: Double = 0.0,
    val totalGastos: Double = 0.0,
    val efectivoTotal: Double = 0.0,
    val ventasCredito: Double = 0.0,
    val totalTransacciones: Int = 0,
    val estado: String = "PENDIENTE",
    val ultimaActualizacion: Long = 0L
)
