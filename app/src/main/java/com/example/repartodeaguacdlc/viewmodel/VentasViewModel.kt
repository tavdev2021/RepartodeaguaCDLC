package com.example.repartodeaguacdlc.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.common.model.AbonoEntity
import com.example.common.model.CorteCajaEntity
import com.example.common.model.CorteCajaFirestoreDto
import com.example.common.model.DetalleVentaEntity
import com.example.common.model.GastoRutaEntity
import com.example.common.model.Productos
import com.example.common.model.VentaConDatos
import com.example.common.model.VentaEntity
import com.example.repartodeaguacdlc.repository.AbonosRepositoryRoom
import com.example.repartodeaguacdlc.repository.CorteCajaRepository
import com.example.repartodeaguacdlc.repository.GastoRutaRepository
import com.example.repartodeaguacdlc.repository.InventarioActualRepository
import com.example.repartodeaguacdlc.repository.InventarioRepositoryRoom
import com.example.repartodeaguacdlc.repository.ProductosRepositoryRoom
import com.example.repartodeaguacdlc.repository.VentasRepositoryRoom
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.UUID
import kotlin.collections.emptyList

fun esDeHoyCorte(timestamp: Long): Boolean {
    val calHoy = Calendar.getInstance()
    val calMov = Calendar.getInstance().apply { timeInMillis = timestamp }
    return calHoy.get(Calendar.YEAR) == calMov.get(Calendar.YEAR) &&
           calHoy.get(Calendar.DAY_OF_YEAR) == calMov.get(Calendar.DAY_OF_YEAR)
}

class VentasViewModel(
    private val ventasRepository: VentasRepositoryRoom,
    private val productosRepository: ProductosRepositoryRoom,
    private val abonosRepository: AbonosRepositoryRoom,
    private val corteCajaRepository: CorteCajaRepository,
    private val inventarioRepository: InventarioRepositoryRoom,
    private val gastoRutaRepository: GastoRutaRepository,
    private val inventarioActualRepository: InventarioActualRepository
): ViewModel() {

    init {
        productosRepository.sincronizarCatalogoFirebase()
    }

    private val _routeId = MutableStateFlow("")
    private val _corteTrigger = MutableStateFlow(0L)
    private val _uiEvent = MutableSharedFlow<String>()
    val uiEvent = _uiEvent.asSharedFlow()

    private val _corteEstado = MutableStateFlow("NINGUNO")
    val corteEstado: StateFlow<String> = _corteEstado.asStateFlow()

    private val _ultimoCorteCloud = MutableStateFlow(0L)

    fun setRouteId(routeId: String) {
        _routeId.value = routeId
        inventarioActualRepository.iniciarSincronizacionContinua(routeId)
        observarEstatusCorte(routeId)
    }

    fun observarEstatusCorte(routeId: String) {
        if (routeId.isBlank()) return
        val inicioDia = getInicioDia()
        FirebaseFirestore.getInstance().collection("cortes_caja")
            .whereEqualTo("routeId", routeId)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val hoyCortes = snapshot.documents.mapNotNull { it.toObject(CorteCajaFirestoreDto::class.java) }
                        .filter { it.fechaCorte >= inicioDia }
                        .sortedByDescending { it.fechaCorte }

                    val ultimoCorte = hoyCortes.firstOrNull()
                    _corteEstado.value = ultimoCorte?.estado ?: "NINGUNO"

                    // Solo avanzamos el timestamp si el último corte fue APROBADO
                    if (ultimoCorte?.estado == "APROBADO") {
                        val maxCorte = ultimoCorte.fechaCorte
                        if (maxCorte > 0) {
                            _ultimoCorteCloud.value = maxCorte
                            corteCajaRepository.setUltimoCorteTimestamp(routeId, maxCorte)
                            refrescarCorte()
                        }
                    }
                }
            }
    }

    fun refrescarCorte() {
        _corteTrigger.value = System.currentTimeMillis()
    }

    // 1. Solo guardamos los IDs y las cantidades seleccionadas (Memoria volatil)
    private val _cantidades = MutableStateFlow<Map<String, Int>>(emptyMap())

    // 2. Combinamos el catálogo de la DB con nuestras cantidades locales
    val productos: StateFlow<List<Productos>> = combine(
        productosRepository.allProductos,
        _cantidades
    ) { catalogo, cantidades ->
        catalogo.map { producto ->
            producto.copy(cantidad = cantidades[producto.id] ?: 0)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Función auxiliar para obtener la medianoche de hoy
    private fun getInicioDia(): Long {
        val calendar = Calendar.getInstance()
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }

    private fun getEffectiveStartTime(routeId: String): Long {
        val inicioDia = getInicioDia()
        val ultimoCorteLocal = corteCajaRepository.getUltimoCorteTimestamp(routeId)
        val ultimoCorteCloud = _ultimoCorteCloud.value
        return maxOf(inicioDia, ultimoCorteLocal, ultimoCorteCloud)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val ventasHoyCount: StateFlow<Int> = combine(_routeId, _corteTrigger) { routeId, _ ->
        routeId
    }.flatMapLatest { routeId ->
        if (routeId.isBlank()) flowOf(0)
        else ventasRepository.getVentasHoyCount(routeId, getEffectiveStartTime(routeId))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initialValue = 0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val ventasEfectivoHoy: StateFlow<Double> = combine(_routeId, _corteTrigger) { routeId, _ ->
        routeId
    }.flatMapLatest { routeId ->
        if (routeId.isBlank()) flowOf(0.0)
        else ventasRepository.getIngresosHoy(getEffectiveStartTime(routeId))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initialValue = 0.0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val abonosHoy: StateFlow<Double> = combine(_routeId, _corteTrigger) { routeId, _ ->
        routeId
    }.flatMapLatest { routeId ->
        if (routeId.isBlank()) flowOf(0.0)
        else abonosRepository.getAbonosRecibidosHoy(getEffectiveStartTime(routeId))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initialValue = 0.0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val gastosHoy: StateFlow<List<GastoRutaEntity>> = combine(_routeId, _corteTrigger) { routeId, _ ->
        routeId
    }.flatMapLatest { routeId ->
        if (routeId.isBlank()) flowOf(emptyList())
        else gastoRutaRepository.getGastosHoy(routeId, getEffectiveStartTime(routeId))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initialValue = emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val totalGastosHoy: StateFlow<Double> = combine(_routeId, _corteTrigger) { routeId, _ ->
        routeId
    }.flatMapLatest { routeId ->
        if (routeId.isBlank()) flowOf(0.0)
        else gastoRutaRepository.getTotalGastosHoy(routeId, getEffectiveStartTime(routeId))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initialValue = 0.0)

    val ingresosHoy: StateFlow<Double> = combine(
        ventasEfectivoHoy,
        abonosHoy,
        totalGastosHoy
    ) { ventasEfectivo, abonosEfectivo, totalGastos ->
        maxOf(0.0, (ventasEfectivo + abonosEfectivo) - totalGastos)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0.0
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val creditoHoy: StateFlow<Double> = combine(_routeId, _corteTrigger) { routeId, _ ->
        routeId
    }.flatMapLatest { routeId ->
        if (routeId.isBlank()) flowOf(0.0)
        else ventasRepository.getCreditoHoy(routeId, getEffectiveStartTime(routeId))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initialValue = 0.0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val ultimaVenta: StateFlow<List<VentaConDatos>> = combine(_routeId, _corteTrigger) { routeId, _ ->
        routeId
    }.flatMapLatest { routeId ->
        if (routeId.isBlank()) flowOf(emptyList())
        else ventasRepository.getUltimaVenta(routeId, getEffectiveStartTime(routeId))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val stockPorProducto: StateFlow<Map<String, Int>> = _routeId.flatMapLatest { routeId ->
        if (routeId.isBlank()) flowOf(emptyMap())
        else {
            inventarioActualRepository.getInventarioPorRuta(routeId).map { lista ->
                lista.associate { it.productoId to it.cantidadDisponible }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = emptyMap())

    fun registrarGasto(concepto: String, monto: Double, tieneComprobante: Boolean, repartidorNombre: String) {
        viewModelScope.launch {
            val routeId = _routeId.value
            if (routeId.isBlank() || monto <= 0 || concepto.isBlank()) return@launch
            gastoRutaRepository.guardarGasto(
                GastoRutaEntity(
                    id = UUID.randomUUID().toString(),
                    routeId = routeId,
                    repartidorNombre = repartidorNombre,
                    concepto = concepto.trim(),
                    monto = monto,
                    tieneComprobante = tieneComprobante,
                    fecha = System.currentTimeMillis(),
                    isSynced = false
                )
            )
            refrescarCorte()
        }
    }

    fun registrarAbonoIndependiente(
        clienteId: String,
        routeId: String,
        montoAbono: Double,
        metodoPago: String,
        notas: String,
        saldoActualPendiente: Double,
        saldoActualAFavor: Double,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            if (montoAbono <= 0) return@launch
            val abono = AbonoEntity(
                clienteId = clienteId,
                routeId = routeId,
                fecha = System.currentTimeMillis(),
                montoAbono = montoAbono,
                metodoPago = metodoPago,
                notas = notas,
                isSynced = false
            )
            abonosRepository.guardarAbono(abono)
            refrescarCorte()
            onSuccess()
        }
    }

    fun finalizarYGuardarCorte(
        efectivoVentas: Double,
        abonosEfectivo: Double,
        totalGastos: Double,
        efectivoTotal: Double,
        ventasCredito: Double,
        totalTransacciones: Int,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            val routeId = _routeId.value
            val corteId = UUID.randomUUID().toString()
            val corte = CorteCajaEntity(
                id = corteId,
                routeId = routeId,
                fechaCorte = System.currentTimeMillis(),
                efectivoVentas = efectivoVentas,
                abonosEfectivo = abonosEfectivo,
                totalGastos = totalGastos,
                efectivoTotal = efectivoTotal,
                ventasCredito = ventasCredito,
                totalTransacciones = totalTransacciones,
                estado = "PENDIENTE",
                isSynced = false
            )
            corteCajaRepository.guardarCorte(corte)
            refrescarCorte()
            onSuccess()
        }
    }

    fun getUltimasVentasPorCliente(clienteId: String): Flow<List<VentaConDatos>> {
        if (clienteId.isBlank()) return flowOf(emptyList())
        return ventasRepository.getUltimasVentasPorCliente(clienteId)
    }

    val totalPagar: StateFlow<Double> = productos.map { lista ->
        lista.sumOf { it.precio * it.cantidad }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val totalArticulos: StateFlow<Int> = productos.map { lista ->
        lista.sumOf { it.cantidad }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    fun actualizarCantidad(productoId: String, nuevaCantidad: Int) {
        if (nuevaCantidad < 0) return
        val stockMap = stockPorProducto.value
        val stockDisponibleParaEsteProducto = stockMap[productoId] ?: 0

        if (nuevaCantidad > stockDisponibleParaEsteProducto) {
            viewModelScope.launch {
                _uiEvent.emit("Stock insuficiente. Disponible: $stockDisponibleParaEsteProducto")
            }
            return
        }

        val current = _cantidades.value.toMutableMap()
        current[productoId] = nuevaCantidad
        _cantidades.value = current
    }

    fun finalizarVenta(
        clienteId: String,
        routeId: String,
        metodoPago: String,
        montoPagado: Double,
        montoCredito: Double,
        nuevoSaldoPendiente: Double,
        nuevoSaldoAFavor: Double,
        montoAbonoAnterior: Double = 0.0,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            val productosSeleccionados = productos.value.filter { it.cantidad > 0 }
            if (productosSeleccionados.isEmpty())
                return@launch

            val ventaId = UUID.randomUUID().toString()

            val venta = VentaEntity(
                id = ventaId,
                clienteId = clienteId,
                routeId = routeId,
                fecha = System.currentTimeMillis(),
                total = productosSeleccionados.sumOf { producto ->
                    producto.precio * producto.cantidad
                },
                metodoPago = metodoPago,
                montoPagado = montoPagado,
                montoCredito = montoCredito,
                isSynced = false,
                ultimaActualizacion = System.currentTimeMillis()
            )

            val detalles = productosSeleccionados.map { producto ->
                DetalleVentaEntity(
                    id = UUID.randomUUID().toString(),
                    ventaId = ventaId,
                    productoId = producto.id,
                    cantidad = producto.cantidad,
                    precioUnitario = producto.precio
                )
            }

            if (montoAbonoAnterior > 0) {
                val abono = AbonoEntity(
                    clienteId = clienteId,
                    routeId = routeId,
                    fecha = System.currentTimeMillis(),
                    montoAbono = montoAbonoAnterior,
                    metodoPago = "Efectivo",
                    notas = "Abono cobrado durante venta",
                    isSynced = false
                )
                abonosRepository.guardarAbono(abono)
            }

            ventasRepository.guardarVentaConAjusteSaldos(
                venta = venta,
                detalles = detalles,
                clienteId = clienteId,
                nuevoSaldoPendiente = nuevoSaldoPendiente,
                nuevoSaldoAFavor = nuevoSaldoAFavor
            )

            // Descontar directamente del inventario actual
            productosSeleccionados.forEach { prod ->
                inventarioActualRepository.actualizarStock(routeId, prod.id, prod.nombre, -prod.cantidad)
            }

            limpiarCarrito()
            onSuccess()
        }
    }

    fun iniciarSincronizacionContinua(routeId: String) {
        ventasRepository.iniciarSincronizacionContinua(routeId)
        productosRepository.sincronizarCatalogoFirebase()
        abonosRepository.iniciarSincronizacionContinua(routeId)
        gastoRutaRepository.iniciarSincronizacionContinua(routeId)
        inventarioActualRepository.iniciarSincronizacionContinua(routeId)
    }

    fun activarRespaldoPendiente() {
        ventasRepository.scheduleSync()
    }

    fun limpiarCarrito() {
        _cantidades.value = emptyMap()
    }
}
