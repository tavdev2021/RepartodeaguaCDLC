package com.example.admin_app.view

import android.app.DatePickerDialog
import android.icu.util.Calendar
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.common.model.CorteCajaFirestoreDto
import com.example.common.model.GastoRutaFirestoreDto
import com.example.common.model.Ruta
import com.example.common.viewmodel.AuthViewModel
import com.google.firebase.firestore.FirebaseFirestore
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminCorteCajaScreen(
    authViewModel: AuthViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val rutas by authViewModel.availableRoutes.collectAsStateWithLifecycle()
    var selectedRutaId by remember { mutableStateOf("TODAS") }
    var expandedRuta by remember { mutableStateOf(false) }

    var todosCortes by remember { mutableStateOf<List<CorteCajaFirestoreDto>>(emptyList()) }
    var todosGastos by remember { mutableStateOf<List<GastoRutaFirestoreDto>>(emptyList()) }
    var filtroPeriodo by remember { mutableStateOf("HOY") }
    var fechaSeleccionadaMillis by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        FirebaseFirestore.getInstance().collection("cortes_caja")
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val lista = snapshot.documents.mapNotNull { it.toObject(CorteCajaFirestoreDto::class.java) }
                    todosCortes = lista.sortedByDescending { it.fechaCorte }
                }
            }

        FirebaseFirestore.getInstance().collection("gastos_ruta")
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val lista = snapshot.documents.mapNotNull { it.toObject(GastoRutaFirestoreDto::class.java) }
                    todosGastos = lista
                }
            }
    }

    val cortesFiltrados = remember(todosCortes, selectedRutaId, filtroPeriodo, fechaSeleccionadaMillis) {
        todosCortes.filter { corte ->
            val matchRuta = selectedRutaId == "TODAS" || corte.routeId == selectedRutaId
            val matchPeriodo = when (filtroPeriodo) {
                "HOY" -> esDeHoyCorteAdmin(corte.fechaCorte)
                "FECHA" -> {
                    val calFiltro = Calendar.getInstance().apply { timeInMillis = fechaSeleccionadaMillis }
                    val calCorte = Calendar.getInstance().apply { timeInMillis = corte.fechaCorte }
                    calCorte.get(Calendar.YEAR) == calFiltro.get(Calendar.YEAR) &&
                    calCorte.get(Calendar.DAY_OF_YEAR) == calFiltro.get(Calendar.DAY_OF_YEAR)
                }
                else -> true
            }
            matchRuta && matchPeriodo
        }
    }

    val cortesAprobados = remember(cortesFiltrados) {
        cortesFiltrados.filter { it.estado == "APROBADO" }
    }

    val totalEfectivoFiltrado = cortesAprobados.sumOf { it.efectivoTotal }
    val totalTransaccionesFiltradas = cortesAprobados.sumOf { it.totalTransacciones }

    val formatoMoneda = remember(totalEfectivoFiltrado) {
        NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX")).format(totalEfectivoFiltrado)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Auditoría de Cortes de Caja", fontWeight = FontWeight.Bold) },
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
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ExposedDropdownMenuBox(
                expanded = expandedRuta,
                onExpandedChange = { expandedRuta = !expandedRuta },
                modifier = Modifier.fillMaxWidth()
            ) {
                val nombreRutaSeleccionada = if (selectedRutaId == "TODAS") "Todas las Rutas" else rutas.find { it.id == selectedRutaId }?.nombre ?: "Seleccionar Ruta"
                OutlinedTextField(
                    value = nombreRutaSeleccionada,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Filtrar por Ruta") },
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filtroPeriodo == "HOY",
                    onClick = { filtroPeriodo = "HOY" },
                    label = { Text("Hoy") }
                )
                FilterChip(
                    selected = filtroPeriodo == "FECHA",
                    onClick = {
                        val cal = Calendar.getInstance()
                        DatePickerDialog(
                            context,
                            { _, year, month, dayOfMonth ->
                                val selectedCal = Calendar.getInstance().apply {
                                    set(year, month, dayOfMonth, 0, 0, 0)
                                }
                                fechaSeleccionadaMillis = selectedCal.timeInMillis
                                filtroPeriodo = "FECHA"
                            },
                            cal.get(Calendar.YEAR),
                            cal.get(Calendar.MONTH),
                            cal.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    },
                    label = {
                        val textoFecha = if (filtroPeriodo == "FECHA") {
                            SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(fechaSeleccionadaMillis))
                        } else {
                            "Por Fecha"
                        }
                        Text(textoFecha)
                    }
                )
                FilterChip(
                    selected = filtroPeriodo == "TODOS",
                    onClick = { filtroPeriodo = "TODOS" },
                    label = { Text("Histórico Completo") }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Icon(Icons.Default.AttachMoney, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(8.dp))
                        Text(formatoMoneda, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                        Text("Efectivo Total", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
                    }
                }
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.height(8.dp))
                        Text("$totalTransaccionesFiltradas", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                        Text("Transacciones", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            Text(
                text = "Listado de Cortes de Caja (${cortesFiltrados.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            if (cortesFiltrados.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text("No hay cortes de caja registrados para los filtros seleccionados", style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    cortesFiltrados.forEach { corte ->
                        val nombreRutaCorte = rutas.find { it.id == corte.routeId }?.nombre ?: "Ruta General"
                        CorteCajaAdminCard(
                            corte = corte,
                            nombreRuta = nombreRutaCorte,
                            todosCortes = todosCortes,
                            todosGastos = todosGastos,
                            onCambiarEstado = { corteId, nuevoEstado ->
                                FirebaseFirestore.getInstance().collection("cortes_caja")
                                    .document(corteId)
                                    .update("estado", nuevoEstado, "ultimaActualizacion", System.currentTimeMillis())
                                    .addOnSuccessListener {
                                        Toast.makeText(context, "Corte actualizado a $nuevoEstado", Toast.LENGTH_SHORT).show()
                                    }
                            }
                        )
                    }
                }
            }
        }
    }
}

fun esDeHoyCorteAdmin(timestamp: Long): Boolean {
    val calHoy = Calendar.getInstance()
    val calMov = Calendar.getInstance().apply { timeInMillis = timestamp }
    return calHoy.get(Calendar.YEAR) == calMov.get(Calendar.YEAR) &&
           calHoy.get(Calendar.DAY_OF_YEAR) == calMov.get(Calendar.DAY_OF_YEAR)
}

@Composable
fun CorteCajaAdminCard(
    corte: CorteCajaFirestoreDto,
    nombreRuta: String,
    todosCortes: List<CorteCajaFirestoreDto>,
    todosGastos: List<GastoRutaFirestoreDto>,
    onCambiarEstado: (String, String) -> Unit
) {
    var showGastosDialog by remember { mutableStateOf(false) }
    val formatoMoneda = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX"))
    val fechaFormateada = remember(corte.fechaCorte) {
        SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(corte.fechaCorte))
    }

    // Filtrar estrictamente los gastos correspondientes al periodo de este corte específico
    val gastosDelCorte = remember(corte, todosCortes, todosGastos) {
        val cortesRuta = todosCortes.filter { it.routeId == corte.routeId }.sortedBy { it.fechaCorte }
        val index = cortesRuta.indexOfFirst { it.id == corte.id }

        val tiempoInicio = if (index > 0) {
            cortesRuta[index - 1].fechaCorte
        } else {
            val cal = Calendar.getInstance().apply {
                timeInMillis = corte.fechaCorte
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            cal.timeInMillis
        }

        todosGastos.filter { g ->
            g.routeId == corte.routeId && g.fecha > tiempoInicio && g.fecha <= corte.fechaCorte
        }
    }

    val (estadoColor, estadoTexto) = when (corte.estado) {
        "APROBADO" -> Color(0xFF2E7D32) to "Aprobado"
        "RECHAZADO" -> Color(0xFFC62828) to "Rechazado"
        else -> Color(0xFFEF6C00) to "Pendiente de Validación"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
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
                    text = nombreRuta,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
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

            Spacer(Modifier.height(8.dp))

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Ventas", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                    Text(formatoMoneda.format(corte.efectivoVentas), fontWeight = FontWeight.Bold)
                }
                Column {
                    Text("Abonos", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                    Text(formatoMoneda.format(corte.abonosEfectivo), fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Gastos", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                    Spacer(Modifier.height(2.dp))
                    Surface(
                        onClick = { showGastosDialog = true },
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                        border = BorderStroke(1.dp, Color(0xFFC62828).copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "- " + formatoMoneda.format(corte.totalGastos),
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFC62828),
                                fontSize = 12.sp
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                                contentDescription = "Ver gastos",
                                tint = Color(0xFFC62828),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Efectivo Neto en Caja:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        formatoMoneda.format(corte.efectivoTotal),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF2E7D32)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Fecha: $fechaFormateada",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Gray
                )
                Text(
                    text = "${corte.totalTransacciones} operac.",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Gray,
                    fontWeight = FontWeight.Bold
                )
            }

            if (corte.estado == "PENDIENTE") {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onCambiarEstado(corte.id, "APROBADO") },
                        modifier = Modifier.weight(1f).height(40.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32))
                    ) {
                        Text("Aprobar Corte", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { onCambiarEstado(corte.id, "RECHAZADO") },
                        modifier = Modifier.weight(1f).height(40.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFC62828)),
                        border = BorderStroke(1.dp, Color(0xFFC62828))
                    ) {
                        Text("Rechazar", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }
    }

    if (showGastosDialog) {
        AlertDialog(
            onDismissRequest = { showGastosDialog = false },
            shape = RoundedCornerShape(20.dp),
            title = { Text("Desglose de Gastos del Corte", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    if (gastosDelCorte.isEmpty()) {
                        Text("No hay gastos detallados en este periodo de corte.", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    } else {
                        gastosDelCorte.forEach { g ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(g.concepto, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                        Text(if (g.tieneComprobante) "Con Ticket" else "Sin Ticket (Autorizado)", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                                    }
                                    Text("- " + formatoMoneda.format(g.monto), fontWeight = FontWeight.Black, color = Color(0xFFC62828))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showGastosDialog = false }, shape = RoundedCornerShape(10.dp)) {
                    Text("Cerrar", fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}
