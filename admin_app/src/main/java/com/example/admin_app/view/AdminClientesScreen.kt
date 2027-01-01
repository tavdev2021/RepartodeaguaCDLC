package com.example.admin_app.view

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.common.model.Clientes
import com.example.common.viewmodel.AuthViewModel
import com.google.firebase.firestore.FirebaseFirestore
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminClientesScreen(
    authViewModel: AuthViewModel,
    onBack: () -> Unit
) {
    val rutas by authViewModel.availableRoutes.collectAsStateWithLifecycle()
    var todosClientes by remember { mutableStateOf<List<Clientes>>(emptyList()) }

    var searchQuery by remember { mutableStateOf("") }
    var selectedRutaId by remember { mutableStateOf("TODAS") }
    var expandedRuta by remember { mutableStateOf(false) }

    // Filtros de actividad y ordenamiento
    var filtroActivos by remember { mutableStateOf("TODOS") } // "TODOS", "ACTIVOS", "INACTIVOS"
    var ordenamiento by remember { mutableStateOf("ALFABETICO") } // "ALFABETICO", "MAYOR_DEUDA", "MENOR_DEUDA"
    var expandedOrden by remember { mutableStateOf(false) }

    // Filtros financieros
    var filtrarConDeuda by remember { mutableStateOf(false) }
    var filtrarAlCorriente by remember { mutableStateOf(false) }
    var filtrarSaldoAFavor by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        FirebaseFirestore.getInstance().collection("clientes")
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val lista = snapshot.documents.mapNotNull { it.toObject(Clientes::class.java) }
                    todosClientes = lista
                }
            }
    }

    // Lista base acotada por la ruta seleccionada
    val clientesRutaBase = remember(todosClientes, selectedRutaId) {
        todosClientes.filter { selectedRutaId == "TODAS" || it.routeId == selectedRutaId }
    }

    // Contadores para los chips de filtro acotados por la ruta seleccionada
    val countTodos = remember(clientesRutaBase) { clientesRutaBase.size }
    val countActivos = remember(clientesRutaBase) { clientesRutaBase.count { it.activo } }
    val countInactivos = remember(clientesRutaBase) { clientesRutaBase.count { !it.activo } }
    val countConDeuda = remember(clientesRutaBase) { clientesRutaBase.count { it.saldoPendiente > 0 } }
    val countAlCorriente = remember(clientesRutaBase) { clientesRutaBase.count { it.saldoPendiente <= 0 && it.saldoAFavor <= 0 } }
    val countSaldoFavor = remember(clientesRutaBase) { clientesRutaBase.count { it.saldoAFavor > 0 } }

    val clientesFiltrados = remember(
        clientesRutaBase,
        searchQuery,
        filtrarConDeuda,
        filtrarAlCorriente,
        filtrarSaldoAFavor,
        filtroActivos,
        ordenamiento
    ) {
        val base = clientesRutaBase.filter { cliente ->
            val matchQuery = searchQuery.isBlank() ||
                    cliente.nombre.contains(searchQuery, ignoreCase = true) ||
                    cliente.telefono.contains(searchQuery, ignoreCase = true)

            val matchActivo = when (filtroActivos) {
                "ACTIVOS" -> cliente.activo
                "INACTIVOS" -> !cliente.activo
                else -> true
            }

            val tieneDeuda = cliente.saldoPendiente > 0
            val tieneSaldoFavor = cliente.saldoAFavor > 0
            val estaAlCorriente = cliente.saldoPendiente <= 0 && cliente.saldoAFavor <= 0

            val matchFinanciero = if (!filtrarConDeuda && !filtrarAlCorriente && !filtrarSaldoAFavor) {
                true
            } else {
                var match = false
                if (filtrarConDeuda && tieneDeuda) match = true
                if (filtrarAlCorriente && estaAlCorriente) match = true
                if (filtrarSaldoAFavor && tieneSaldoFavor) match = true
                match
            }

            matchQuery && matchActivo && matchFinanciero
        }

        when (ordenamiento) {
            "MAYOR_DEUDA" -> base.sortedByDescending { it.saldoPendiente }
            "MENOR_DEUDA" -> base.sortedBy { it.saldoPendiente }
            else -> base.sortedBy { it.nombre }
        }
    }

    val formatoMoneda = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX"))

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Directorio de Clientes", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Regresar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // --- BARRA DE BÚSQUEDA ESTILO CÁPSULA (PILL) ---
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                shadowElevation = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Buscar por nombre o teléfono...", color = Color.Gray) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Limpiar")
                            }
                        }
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        disabledBorderColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // --- TARJETAS DE FILTRO RUTA Y ORDEN ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Tarjeta Ruta
                Box(modifier = Modifier.weight(1f)) {
                    ExposedDropdownMenuBox(
                        expanded = expandedRuta,
                        onExpandedChange = { expandedRuta = !expandedRuta }
                    ) {
                        val nombreRutaSeleccionada = if (selectedRutaId == "TODAS") "Todas las Rutas" else rutas.find { it.id == selectedRutaId }?.nombre ?: "Seleccionar Ruta"

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Map, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Ruta:", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                                    Text(nombreRutaSeleccionada, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedRuta)
                            }
                        }

                        ExposedDropdownMenu(
                            expanded = expandedRuta,
                            onDismissRequest = { expandedRuta = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Todas las Rutas") },
                                onClick = {
                                    selectedRutaId = "TODAS"
                                    expandedRuta = false
                                }
                            )
                            rutas.forEach { ruta ->
                                DropdownMenuItem(
                                    text = { Text(ruta.nombre) },
                                    onClick = {
                                        selectedRutaId = ruta.id
                                        expandedRuta = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Tarjeta Orden
                Box(modifier = Modifier.weight(1f)) {
                    ExposedDropdownMenuBox(
                        expanded = expandedOrden,
                        onExpandedChange = { expandedOrden = !expandedOrden }
                    ) {
                        val textoOrden = when (ordenamiento) {
                            "MAYOR_DEUDA" -> "Mayor Deuda"
                            "MENOR_DEUDA" -> "Menor Deuda"
                            else -> "Nombre (A-Z)"
                        }

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Orden:", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                                    Text(textoOrden, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                                Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.Gray)
                            }
                        }

                        ExposedDropdownMenu(
                            expanded = expandedOrden,
                            onDismissRequest = { expandedOrden = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Nombre (A-Z)") },
                                onClick = {
                                    ordenamiento = "ALFABETICO"
                                    expandedOrden = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Mayor Deuda") },
                                onClick = {
                                    ordenamiento = "MAYOR_DEUDA"
                                    expandedOrden = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Menor Deuda") },
                                onClick = {
                                    ordenamiento = "MENOR_DEUDA"
                                    expandedOrden = false
                                }
                            )
                        }
                    }
                }
            }

            // --- CHIPS DE FILTROS ESTILO PÍLLORA ---
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = filtroActivos == "TODOS",
                        onClick = { filtroActivos = "TODOS" },
                        label = { Text("Todos ($countTodos)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF1976D2),
                            selectedLabelColor = Color.White
                        )
                    )
                }
                item {
                    FilterChip(
                        selected = filtroActivos == "ACTIVOS",
                        onClick = { filtroActivos = "ACTIVOS" },
                        label = { Text("Solo Activos ($countActivos)") },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF2E7D32))
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF1976D2),
                            selectedLabelColor = Color.White
                        )
                    )
                }
                item {
                    FilterChip(
                        selected = filtroActivos == "INACTIVOS",
                        onClick = { filtroActivos = "INACTIVOS" },
                        label = { Text("Inactivos ($countInactivos)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF1976D2),
                            selectedLabelColor = Color.White
                        )
                    )
                }
                item {
                    FilterChip(
                        selected = filtrarConDeuda,
                        onClick = { filtrarConDeuda = !filtrarConDeuda },
                        label = { Text("Con Deuda ($countConDeuda)") },
                        leadingIcon = { Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(14.dp), tint = if (filtrarConDeuda) Color.White else Color(0xFFC62828)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF1976D2),
                            selectedLabelColor = Color.White
                        )
                    )
                }
                item {
                    FilterChip(
                        selected = filtrarAlCorriente,
                        onClick = { filtrarAlCorriente = !filtrarAlCorriente },
                        label = { Text("Al Corriente ($countAlCorriente)") },
                        leadingIcon = { Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp), tint = if (filtrarAlCorriente) Color.White else Color(0xFF2E7D32)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF1976D2),
                            selectedLabelColor = Color.White
                        )
                    )
                }
                item {
                    FilterChip(
                        selected = filtrarSaldoAFavor,
                        onClick = { filtrarSaldoAFavor = !filtrarSaldoAFavor },
                        label = { Text("A Favor ($countSaldoFavor)") },
                        leadingIcon = { Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp), tint = if (filtrarSaldoAFavor) Color.White else Color(0xFF1565C0)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF1976D2),
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            Text(
                text = "Resultados (${clientesFiltrados.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color.Gray
            )

            if (clientesFiltrados.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Box(modifier = Modifier.fillMaxWidth().fillMaxHeight(), contentAlignment = Alignment.Center) {
                        Text("No se encontraron clientes con los filtros seleccionados", style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(clientesFiltrados) { cliente ->
                        val nombreRutaCliente = rutas.find { it.id == cliente.routeId }?.nombre ?: "Sin Ruta"
                        AdminClienteCard(cliente, nombreRutaCliente, formatoMoneda)
                    }
                }
            }
        }
    }
}

@Composable
fun AdminClienteCard(cliente: Clientes, nombreRuta: String, formatoMoneda: NumberFormat) {
    val iniciales = remember(cliente.nombre) {
        cliente.nombre.split(" ").mapNotNull { it.firstOrNull()?.toString() }.take(2).joinToString("").uppercase()
    }

    // Gradiente elegante para el avatar circular
    val gradientBrush = remember(cliente.nombre) {
        val hash = cliente.nombre.hashCode()
        val colorStart = when (hash % 3) {
            0 -> Color(0xFF1976D2) // Azul
            1 -> Color(0xFF7B1FA2) // Morado
            else -> Color(0xFF00897B) // Teal
        }
        val colorEnd = when (hash % 3) {
            0 -> Color(0xFF42A5F5)
            1 -> Color(0xFFAB47BC)
            else -> Color(0xFF26A69A)
        }
        Brush.linearGradient(listOf(colorStart, colorEnd))
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Avatar con gradiente y punto de estado activo
                    Box {
                        Surface(
                            shape = CircleShape,
                            shadowElevation = 3.dp,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(gradientBrush),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = iniciales.ifBlank { "CL" },
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    fontSize = 16.sp
                                )
                            }
                        }

                        // Indicador de estatus activo
                        if (cliente.activo) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF2E7D32),
                                border = BorderStroke(2.dp, MaterialTheme.colorScheme.surface),
                                modifier = Modifier
                                    .size(14.dp)
                                    .align(Alignment.BottomEnd)
                            ) {}
                        }
                    }

                    Column {
                        Text(
                            text = cliente.nombre,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        // Insignia de ruta suave (Estilo menta/teal)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFE0F2F1),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Text(
                                text = nombreRuta,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF00695C),
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                // Chevron flecha derecha
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = Color.Gray,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(Modifier.height(10.dp))

            if (cliente.telefono.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Phone, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(14.dp))
                    Text(cliente.telefono, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                }
            }
            if (cliente.direccion.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 2.dp)) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(14.dp))
                    Text(cliente.direccion, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                }
            }

            Spacer(Modifier.height(14.dp))

            // Footer Financiero Dividido en Dos Mitades
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Columna Izquierda: Deuda Pendiente
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (cliente.saldoPendiente <= 0) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF2E7D32), modifier = Modifier.size(18.dp))
                        }
                        Column {
                            Text("Deuda Pendiente", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                            Text(
                                formatoMoneda.format(cliente.saldoPendiente),
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp,
                                color = if (cliente.saldoPendiente > 0) Color(0xFFC62828) else Color(0xFF2E7D32)
                            )
                        }
                    }

                    // Línea divisoria central
                    VerticalDivider(
                        modifier = Modifier
                            .height(32.dp)
                            .padding(horizontal = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )

                    // Columna Derecha: Saldo a Favor
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text("Saldo a Favor", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                        Text(
                            formatoMoneda.format(cliente.saldoAFavor),
                            fontWeight = FontWeight.Black,
                            fontSize = 14.sp,
                            color = if (cliente.saldoAFavor > 0) Color(0xFF1565C0) else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
