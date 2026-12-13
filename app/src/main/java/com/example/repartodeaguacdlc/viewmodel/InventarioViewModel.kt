package com.example.repartodeaguacdlc.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.common.model.MovimientoInventarioEntity
import com.example.common.model.ProductStockInfo
import com.example.repartodeaguacdlc.repository.InventarioActualRepository
import com.example.repartodeaguacdlc.repository.InventarioRepositoryRoom
import com.example.repartodeaguacdlc.repository.ProductosRepositoryRoom
import com.example.repartodeaguacdlc.repository.VentasRepositoryRoom
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class InventarioViewModel(
    private val inventarioRepository: InventarioRepositoryRoom,
    private val ventasRepository: VentasRepositoryRoom,
    private val productosRepository: ProductosRepositoryRoom,
    private val inventarioActualRepository: InventarioActualRepository
): ViewModel() {

    private val _routeId = MutableStateFlow("")

    fun setRouteId(routeId: String) {
        _routeId.value = routeId
        inventarioRepository.iniciarSincronizacionContinua(routeId)
        inventarioActualRepository.iniciarSincronizacionContinua(routeId)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val movimientosPendientes: StateFlow<List<MovimientoInventarioEntity>> = _routeId.flatMapLatest { routeId ->
        if (routeId.isBlank()) flowOf(emptyList())
        else inventarioRepository.getMovimientosPendientes(routeId)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initialValue = emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val historialMovimientos: StateFlow<List<MovimientoInventarioEntity>> = _routeId.flatMapLatest { routeId ->
        if (routeId.isBlank()) flowOf(emptyList())
        else inventarioRepository.getMovimientosPorRuta(routeId)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initialValue = emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val stockPorProducto: StateFlow<List<ProductStockInfo>> = _routeId.flatMapLatest { routeId ->
        if (routeId.isBlank()) flowOf(emptyList())
        else {
            combine(
                inventarioActualRepository.getInventarioPorRuta(routeId),
                inventarioRepository.getMovimientosPorRuta(routeId),
                productosRepository.allProductos
            ) { inventarioActual, movimientos, productos ->
                val aprobados = movimientos.filter { it.estado == "APROBADO" }
                val stockMap = inventarioActual.associate { it.productoId to it.cantidadDisponible }

                productos.map { prod ->
                    val cargas = aprobados.filter { (it.productoId == prod.id || it.productoNombre == prod.nombre) && (it.tipo == "CARGA_INICIAL" || it.tipo == "RECARGA" || it.tipo == "AJUSTE_POSITIVO") }.sumOf { it.cantidad }
                    val mermas = aprobados.filter { (it.productoId == prod.id || it.productoNombre == prod.nombre) && (it.tipo == "MERMA" || it.tipo == "AJUSTE_NEGATIVO") }.sumOf { it.cantidad }
                    val disponible = stockMap[prod.id] ?: 0

                    ProductStockInfo(
                        productoId = prod.id,
                        productoNombre = prod.nombre,
                        cargaInicial = cargas,
                        ventas = maxOf(0, cargas - mermas - disponible),
                        mermas = mermas,
                        stockDisponible = disponible
                    )
                }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = emptyList())

    fun aceptarMovimiento(id: String) {
        viewModelScope.launch {
            val movs = historialMovimientos.value
            val mov = movs.find { it.id == id }
            if (mov != null && mov.estado != "APROBADO") {
                val delta = when (mov.tipo) {
                    "CARGA_INICIAL", "RECARGA", "AJUSTE_POSITIVO" -> mov.cantidad
                    "MERMA", "AJUSTE_NEGATIVO" -> -mov.cantidad
                    else -> 0
                }
                inventarioActualRepository.actualizarStock(mov.routeId, mov.productoId, mov.productoNombre, delta)
            }
            inventarioRepository.actualizarEstadoMovimiento(id, "APROBADO")
        }
    }

    fun rechazarMovimiento(id: String) {
        viewModelScope.launch {
            inventarioRepository.actualizarEstadoMovimiento(id, "RECHAZADO")
        }
    }
}
