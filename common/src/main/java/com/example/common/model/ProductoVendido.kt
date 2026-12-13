package com.example.common.model

data class ProductoVendido(
    val productoId: String = "",
    val total: Int = 0
)

data class ProductStockInfo(
    val productoId: String = "",
    val productoNombre: String = "",
    val cargaInicial: Int = 0,
    val recargas: Int = 0,
    val ventas: Int = 0,
    val mermas: Int = 0,
    val stockDisponible: Int = 0
)
