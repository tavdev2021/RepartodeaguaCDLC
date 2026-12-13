package com.example.admin_app.view

import android.icu.util.Calendar
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.common.model.MovimientoInventarioEntity
import com.example.common.model.ProductStockInfo
import com.example.common.model.Productos
import com.example.common.model.Ruta
import com.example.common.model.VentaFirestoreDto
import com.example.common.viewmodel.AuthViewModel
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

fun esDeHoy(timestamp: Long): Boolean {
    val calHoy = Calendar.getInstance()
    val calMov = Calendar.getInstance().apply { timeInMillis = timestamp }
    return calHoy.get(Calendar.YEAR) == calMov.get(Calendar.YEAR) &&
           calHoy.get(Calendar.DAY_OF_YEAR) == calMov.get(Calendar.DAY_OF_YEAR)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminInventarioScreen(
    authViewModel: AuthViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val rutas by authViewModel.availableRoutes.collectAsStateWithLifecycle()
    var selectedRuta by remember { mutableStateOf<Ruta?>(null) }

    var aprobadosMovs by remember { mutableStateOf<List<MovimientoInventarioEntity>>(emptyList()) }
    var todosMovs by remember { mutableStateOf<List<MovimientoInventarioEntity>>(emptyList()) }
    var ventasList by remember { mutableStateOf<List<VentaFirestoreDto>>(emptyList()) }
    var productosDisponibles by remember { mutableStateOf<List<Productos>>(emptyList()) }

    var selectedTab by remember { mutableIntStateOf(0) } // 0: Stock Actual, 1: Historial
    val pagerState = rememberPagerState(pageCount = { 2 })

    var filtroHistorial by remember { mutableStateOf("HOY") } // "HOY", "FECHA", "TODOS"
    var fechaSeleccionadaMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val movimientosFiltrados = remember(todosMovs, filtroHistorial, fechaSeleccionadaMillis) {
        when (filtroHistorial) {
            "HOY" -> todosMovs.filter { esDeHoy(it.fecha) }
            "FECHA" -> {
                val calFiltro = Calendar.getInstance().apply { timeInMillis = fechaSeleccionadaMillis }
                todosMovs.filter { mov ->
                    val calMov = Calendar.getInstance().apply { timeInMillis = mov.fecha }
                    calMov.get(Calendar.YEAR) == calFiltro.get(Calendar.YEAR) &&
                    calMov.get(Calendar.DAY_OF_YEAR) == calFiltro.get(Calendar.DAY_OF_YEAR)
                }
            }
            else -> todosMovs
        }
    }

    LaunchedEffect(selectedTab) {
        if (pagerState.currentPage != selectedTab) {
            pagerState.animateScrollToPage(selectedTab)
        }
    }
    LaunchedEffect(pagerState.currentPage) {
        selectedTab = pagerState.currentPage
    }

    var showDialogTipo by remember { mutableStateOf<String?>(null) }
    var cantidadInput by remember { mutableStateOf("") }
    var productoInput by remember { mutableStateOf("") }
    var selectedProductoObj by remember { mutableStateOf<Productos?>(null) }
    var motivoInput by remember { mutableStateOf("") }
    var expandedProducto by remember { mutableStateOf(false) }

    var tipoAjusteManual by remember { mutableStateOf("AJUSTE_POSITIVO") }
    var expandedTipoAjuste by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        FirebaseFirestore.getInstance().collection("productos")
            .whereEqualTo("activo", true)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val lista = snapshot.documents.mapNotNull { it.toObject(Productos::class.java) }
                    productosDisponibles = lista
                    if (lista.isNotEmpty() && selectedProductoObj == null) {
                        selectedProductoObj = lista.first()
                        productoInput = lista.first().nombre
                    }
                }
            }
    }

    LaunchedEffect(rutas) {
        if (selectedRuta == null && rutas.isNotEmpty()) {
            selectedRuta = rutas.first()
        }
    }

    LaunchedEffect(selectedRuta) {
        val ruta = selectedRuta ?: return@LaunchedEffect
        val db = FirebaseFirestore.getInstance()

        db.collection("movimientos_inventario")
            .whereEqualTo("routeId", ruta.id)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val lista = snapshot.documents.mapNotNull { it.toObject(MovimientoInventarioEntity::class.java) }
                    todosMovs = lista.sortedByDescending { it.fecha }
                    aprobadosMovs = lista.filter { it.estado == "APROBADO" }
                }
            }

        db.collection("ventas")
            .whereEqualTo("routeId", ruta.id)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    ventasList = snapshot.documents.mapNotNull { it.toObject(VentaFirestoreDto::class.java) }
                }
            }
    }

    // Calcular stock por producto (incluyendo ajustes positivos y negativos)
    val stockPorProducto = productosDisponibles.map { prod ->
        val cargas = aprobadosMovs.filter { (it.productoId == prod.id || it.productoNombre == prod.nombre) && (it.tipo == "CARGA_INICIAL" || it.tipo == "RECARGA" || it.tipo == "AJUSTE_POSITIVO") }.sumOf { it.cantidad }
        val mermas = aprobadosMovs.filter { (it.productoId == prod.id || it.productoNombre == prod.nombre) && (it.tipo == "MERMA" || it.tipo == "AJUSTE_NEGATIVO") }.sumOf { it.cantidad }
        val ventas = ventasList.sumOf { venta ->
            venta.detalles.filter { it.productoId == prod.id }.sumOf { it.cantidad }
        }
        val disponible = maxOf(0, cargas - (ventas + mermas))

        ProductStockInfo(
            productoId = prod.id,
            productoNombre = prod.nombre,
            cargaInicial = cargas,
            ventas = ventas,
            mermas = mermas,
            stockDisponible = disponible
        )
    }

    var expandedRuta by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Gestión de Inventario", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Regresar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ExposedDropdownMenuBox(
                expanded = expandedRuta,
                onExpandedChange = { expandedRuta = !expandedRuta },
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = selectedRuta?.nombre ?: "Selecciona una ruta",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Ruta a Administrar") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedRuta) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true)
                )

                ExposedDropdownMenu(
                    expanded = expandedRuta,
                    onDismissRequest = { expandedRuta = false }
                ) {
                    rutas.forEach { ruta ->
                        DropdownMenuItem(
                            text = { Text(ruta.nombre) },
                            onClick = {
                                selectedRuta = ruta
                                expandedRuta = false
                            }
                        )
                    }
                }
            }

            // Pestañas (Tabs)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.fillMaxWidth()
            ) {
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = Color.Transparent,
                    divider = {}
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Stock Actual", fontWeight = FontWeight.Bold) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Historial Hoy", fontWeight = FontWeight.Bold)
                                if (todosMovs.any { it.estado == "PENDIENTE" }) {
                                    Spacer(Modifier.width(4.dp))
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(8.dp)
                                    ) {}
                                }
                            }
                        }
                    )
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { page ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    when (page) {
                        0 -> {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Existencias en Camión por Producto",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )

                                if (stockPorProducto.isEmpty()) {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                    ) {
                                        Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                            Text("No hay productos activos en el catálogo", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                        }
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        stockPorProducto.forEach { prodStock ->
                                            AdminProductSummaryCard(prodStock)
                                        }
                                    }
                                }

                                Spacer(Modifier.height(8.dp))

                                Text(
                                    text = "Acciones de Inventario",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )

                                Button(
                                    onClick = { showDialogTipo = "CARGA_INICIAL"; cantidadInput = ""; motivoInput = "" },
                                    modifier = Modifier.fillMaxWidth().height(52.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Default.AddCircle, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Asignar Carga Inicial", fontWeight = FontWeight.Bold)
                                }

                                Button(
                                    onClick = { showDialogTipo = "RECARGA"; cantidadInput = ""; motivoInput = "" },
                                    modifier = Modifier.fillMaxWidth().height(52.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                                ) {
                                    Icon(Icons.Default.LocalShipping, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Registrar Recarga en Ruta", fontWeight = FontWeight.Bold)
                                }

                                Button(
                                    onClick = { showDialogTipo = "MERMA"; cantidadInput = ""; motivoInput = "" },
                                    modifier = Modifier.fillMaxWidth().height(52.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                ) {
                                    Icon(Icons.Default.Warning, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Registrar Merma (Daño)", fontWeight = FontWeight.Bold)
                                }

                                Button(
                                    onClick = { showDialogTipo = "AJUSTE_MANUAL"; cantidadInput = ""; motivoInput = ""; tipoAjusteManual = "AJUSTE_POSITIVO" },
                                    modifier = Modifier.fillMaxWidth().height(52.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary)
                                ) {
                                    Icon(Icons.Default.Inventory, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Ajuste Manual de Inventario", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        1 -> {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Historial de Solicitudes",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )

                                // Filtros Chips (Admin)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = filtroHistorial == "HOY",
                                        onClick = { filtroHistorial = "HOY" },
                                        label = { Text("Hoy") }
                                    )
                                    FilterChip(
                                        selected = filtroHistorial == "FECHA",
                                        onClick = {
                                            val cal = Calendar.getInstance()
                                            android.app.DatePickerDialog(
                                                context,
                                                { _, year, month, dayOfMonth ->
                                                    val selectedCal = Calendar.getInstance().apply {
                                                        set(year, month, dayOfMonth, 0, 0, 0)
                                                    }
                                                    fechaSeleccionadaMillis = selectedCal.timeInMillis
                                                    filtroHistorial = "FECHA"
                                                },
                                                cal.get(Calendar.YEAR),
                                                cal.get(Calendar.MONTH),
                                                cal.get(Calendar.DAY_OF_MONTH)
                                            ).show()
                                        },
                                        label = {
                                            val textoFecha = if (filtroHistorial == "FECHA") {
                                                SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(fechaSeleccionadaMillis))
                                            } else {
                                                "Por Fecha"
                                            }
                                            Text(textoFecha)
                                        }
                                    )
                                    FilterChip(
                                        selected = filtroHistorial == "TODOS",
                                        onClick = { filtroHistorial = "TODOS" },
                                        label = { Text("Histórico Completo") }
                                    )
                                }

                                if (movimientosFiltrados.isEmpty()) {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                    ) {
                                        Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                            Text("No hay solicitudes registradas para este filtro", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                        }
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        movimientosFiltrados.forEach { mov ->
                                            AdminMovimientoItemCard(mov)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialogTipo != null) {
        val tipoActual = showDialogTipo!!
        val tituloDialogo = when (tipoActual) {
            "CARGA_INICIAL" -> "Asignar Carga Inicial"
            "RECARGA" -> "Registrar Recarga"
            "MERMA" -> "Registrar Merma (Daño)"
            else -> "Ajuste Manual de Inventario"
        }

        AlertDialog(
            onDismissRequest = { showDialogTipo = null },
            shape = RoundedCornerShape(20.dp),
            title = { Text(tituloDialogo, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Ruta: ${selectedRuta?.nombre ?: ""}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )

                    if (tipoActual == "AJUSTE_MANUAL") {
                        ExposedDropdownMenuBox(
                            expanded = expandedTipoAjuste,
                            onExpandedChange = { expandedTipoAjuste = !expandedTipoAjuste },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = if (tipoAjusteManual == "AJUSTE_POSITIVO") "Aumentar Stock (Entrada +)" else "Disminuir Stock (Salida -)",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Tipo de Ajuste") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedTipoAjuste) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true)
                            )
                            ExposedDropdownMenu(
                                expanded = expandedTipoAjuste,
                                onDismissRequest = { expandedTipoAjuste = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Aumentar Stock (Entrada +)") },
                                    onClick = {
                                        tipoAjusteManual = "AJUSTE_POSITIVO"
                                        expandedTipoAjuste = false
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Disminuir Stock (Salida -)") },
                                    onClick = {
                                        tipoAjusteManual = "AJUSTE_NEGATIVO"
                                        expandedTipoAjuste = false
                                    }
                                )
                            }
                        }
                    }

                    ExposedDropdownMenuBox(
                        expanded = expandedProducto,
                        onExpandedChange = { expandedProducto = !expandedProducto },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = productoInput,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Seleccionar Producto") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedProducto) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true)
                        )
                        ExposedDropdownMenu(
                            expanded = expandedProducto,
                            onDismissRequest = { expandedProducto = false }
                        ) {
                            productosDisponibles.forEach { prod ->
                                DropdownMenuItem(
                                    text = { Text("${prod.nombre} ($${prod.precio})") },
                                    onClick = {
                                        productoInput = prod.nombre
                                        selectedProductoObj = prod
                                        expandedProducto = false
                                    }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = cantidadInput,
                        onValueChange = { if (it.all { char -> char.isDigit() }) cantidadInput = it },
                        label = { Text("Cantidad") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = motivoInput,
                        onValueChange = { motivoInput = it },
                        label = { Text("Motivo / Notas (Opcional)") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { })
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cantidad = cantidadInput.toIntOrNull() ?: 0
                        if (cantidad <= 0 || selectedRuta == null || selectedProductoObj == null) {
                            Toast.makeText(context, "Ingresa una cantidad y producto válido", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val ruta = selectedRuta!!
                        val prod = selectedProductoObj!!
                        showDialogTipo = null

                        val finalTipo = if (tipoActual == "AJUSTE_MANUAL") tipoAjusteManual else tipoActual

                        val movId = UUID.randomUUID().toString()
                        val movimiento = MovimientoInventarioEntity(
                            id = movId,
                            routeId = ruta.id,
                            tipo = finalTipo,
                            estado = "PENDIENTE",
                            productoId = prod.id,
                            productoNombre = prod.nombre,
                            cantidad = cantidad,
                            motivo = motivoInput,
                            fecha = System.currentTimeMillis(),
                            isSynced = true
                        )

                        FirebaseFirestore.getInstance()
                            .collection("movimientos_inventario")
                            .document(movId)
                            .set(movimiento)
                            .addOnSuccessListener {
                                Toast.makeText(context, "Movimiento enviado a validación del repartidor", Toast.LENGTH_LONG).show()
                            }
                            .addOnFailureListener {
                                Toast.makeText(context, "Error al enviar movimiento", Toast.LENGTH_LONG).show()
                            }
                    },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Enviar a Validar", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialogTipo = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
fun AdminProductSummaryCard(prodStock: ProductStockInfo) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Inventory,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(Modifier.width(8.dp))

                Text(
                    text = prodStock.productoNombre.uppercase(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f)
                )
            }

            Spacer(Modifier.height(6.dp))

            Text(
                text = "${prodStock.stockDisponible} unidades disp.",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Carga", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
                    Text("${prodStock.cargaInicial}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Vendidos", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
                    Text("${prodStock.ventas}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Mermas", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
                    Text("${prodStock.mermas}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall, color = Color(0xFFC62828))
                }
            }
        }
    }
}

@Composable
fun AdminMovimientoItemCard(movimiento: MovimientoInventarioEntity) {
    val (estadoColor, estadoTexto) = when (movimiento.estado) {
        "APROBADO" -> Color(0xFF2E7D32) to "Aceptado por Repartidor"
        "RECHAZADO" -> Color(0xFFC62828) to "Rechazado (Discrepancia)"
        else -> Color(0xFFEF6C00) to "Pendiente de Validación"
    }

    val fechaFormateada = remember(movimiento.fecha) {
        SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(movimiento.fecha))
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, estadoColor.copy(alpha = 0.3f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = movimiento.tipo,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    color = estadoColor.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = estadoTexto,
                        color = estadoColor,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${movimiento.cantidad}x ${movimiento.productoNombre}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            if (movimiento.motivo.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Nota: ${movimiento.motivo}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = fechaFormateada,
                style = MaterialTheme.typography.labelSmall,
                color = Color.Gray
            )
        }
    }
}
