package com.example.repartodeaguacdlc.view

import android.icu.util.Calendar
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalAtm
import androidx.compose.material.icons.filled.Money
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.common.model.GastoRutaEntity
import com.example.repartodeaguacdlc.viewmodel.VentasViewModel
import java.text.DateFormat
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CorteCajaScreen(
    ventasViewModel: VentasViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val ventasCount by ventasViewModel.ventasHoyCount.collectAsStateWithLifecycle()
    val efectivoVentas by ventasViewModel.ventasEfectivoHoy.collectAsStateWithLifecycle()
    val abonosHoy by ventasViewModel.abonosHoy.collectAsStateWithLifecycle()
    val creditoHoy by ventasViewModel.creditoHoy.collectAsStateWithLifecycle()
    val efectivoTotalCaja by ventasViewModel.ingresosHoy.collectAsStateWithLifecycle()
    val gastosHoy by ventasViewModel.gastosHoy.collectAsStateWithLifecycle()
    val totalGastosHoy by ventasViewModel.totalGastosHoy.collectAsStateWithLifecycle()
    val corteEstado by ventasViewModel.corteEstado.collectAsStateWithLifecycle()

    var showConfirmDialog by remember { mutableStateOf(false) }
    var showTicketDialog by remember { mutableStateOf(false) }
    var showGastoDialog by remember { mutableStateOf(false) }

    var corteEnviadoEfectivo by remember { mutableDoubleStateOf(0.0) }
    var corteEnviadoVentas by remember { mutableDoubleStateOf(0.0) }
    var corteEnviadoAbonos by remember { mutableDoubleStateOf(0.0) }
    var corteEnviadoCredito by remember { mutableDoubleStateOf(0.0) }
    var corteEnviadoGastos by remember { mutableDoubleStateOf(0.0) }
    var corteEnviadoTransacciones by remember { mutableIntStateOf(0) }

    var conceptoGasto by remember { mutableStateOf("") }
    var montoGasto by remember { mutableStateOf("") }
    var tieneComprobante by remember { mutableStateOf(true) }

    val calendar = Calendar.getInstance().time
    val dateFormat = DateFormat.getDateInstance(DateFormat.FULL).format(calendar)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "Corte de Caja y Gastos",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = dateFormat,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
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
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // --- ESTATUS EN TIEMPO REAL DEL CORTE ---
            if (corteEstado != "NINGUNO") {
                val (estadoColor, estadoTexto, estadoDesc) = when (corteEstado) {
                    "APROBADO" -> Triple(Color(0xFF2E7D32), "¡Corte Aprobado por Admin!", "El administrador ha validado y aprobado tu corte de caja.")
                    "RECHAZADO" -> Triple(Color(0xFFC62828), "⚠️ Corte Rechazado", "El administrador rechazó el corte por discrepancia. Corrige y reenvía.")
                    else -> Triple(Color(0xFFEF6C00), "⏳ Corte Pendiente de Validación", "Tu reporte fue enviado y está en espera de revisión por el administrador.")
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = estadoColor.copy(alpha = 0.1f)),
                    border = BorderStroke(1.dp, estadoColor)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (corteEstado == "APROBADO") Icons.Default.CheckCircle else Icons.Default.Warning,
                            contentDescription = null,
                            tint = estadoColor,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = estadoTexto, fontWeight = FontWeight.Bold, color = estadoColor, style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(2.dp))
                            Text(text = estadoDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // --- TARJETA PRINCIPAL: EFECTIVO TOTAL EN CAJA ---
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                        modifier = Modifier.size(56.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocalAtm,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(12.dp)
                                .fillMaxSize()
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = "EFECTIVO NETO EN CAJA",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                        letterSpacing = 1.sp
                    )

                    Spacer(Modifier.height(4.dp))

                    Text(
                        text = "$${String.format(Locale.getDefault(), "%.2f", efectivoTotalCaja)}",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = "Ventas + Abonos menos Gastos de Ruta",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center
                    )
                }
            }

            // --- TARJETAS DE DESGLOSE ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricItemCard(
                    modifier = Modifier.weight(1f),
                    title = "Ventas Efectivo",
                    value = "$${String.format(Locale.getDefault(), "%.2f", efectivoVentas)}",
                    icon = Icons.Default.ShoppingCart,
                    color = Color(0xFF2E7D32)
                )
                MetricItemCard(
                    modifier = Modifier.weight(1f),
                    title = "Abonos Cobrados",
                    value = "$${String.format(Locale.getDefault(), "%.2f", abonosHoy)}",
                    icon = Icons.Default.Money,
                    color = Color(0xFF1565C0)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricItemCard(
                    modifier = Modifier.weight(1f),
                    title = "Gastos de Ruta",
                    value = "- $${String.format(Locale.getDefault(), "%.2f", totalGastosHoy)}",
                    icon = Icons.Default.Receipt,
                    color = Color(0xFFC62828)
                )
                MetricItemCard(
                    modifier = Modifier.weight(1f),
                    title = "Total Transacciones",
                    value = "$ventasCount",
                    icon = Icons.Default.ShoppingCart,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(Modifier.height(4.dp))

            // --- SECCIÓN DE GASTOS DE RUTA (CON BOTÓN DE REGISTRO) ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Gastos de Ruta Registrados", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Button(
                    onClick = { showGastoDialog = true; conceptoGasto = ""; montoGasto = ""; tieneComprobante = true },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Registrar Gasto", fontSize = 12.sp)
                }
            }

            if (gastosHoy.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        Text("No se han registrado gastos de ruta hoy", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    gastosHoy.forEach { gasto ->
                        GastoItemCard(gasto)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            val estaPendiente = corteEstado == "PENDIENTE"
            val tieneVentasOCaja = efectivoTotalCaja > 0 || ventasCount > 0 || totalGastosHoy > 0

            // --- BOTÓN DE CIERRE Y ENVÍO A ADMIN ---
            Button(
                onClick = {
                    if (estaPendiente) {
                        Toast.makeText(context, "Ya tienes un corte pendiente de aprobación por el Administrador", Toast.LENGTH_SHORT).show()
                    } else if (tieneVentasOCaja) {
                        showConfirmDialog = true
                    } else {
                        Toast.makeText(context, "No hay transacciones para realizar un corte", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (estaPendiente) Color(0xFFEF6C00) else MaterialTheme.colorScheme.primary
                )
            ) {
                Icon(if (estaPendiente) Icons.Default.Warning else Icons.Default.Print, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    when {
                        estaPendiente -> "Corte Pendiente de Aprobación"
                        tieneVentasOCaja -> "Enviar Corte de Caja a Admin"
                        else -> "Sin Ventas para Corte"
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
        }
    }

    // --- DIÁLOGO DE REGISTRO DE GASTO ---
    if (showGastoDialog) {
        AlertDialog(
            onDismissRequest = { showGastoDialog = false },
            shape = RoundedCornerShape(20.dp),
            title = { Text("Registrar Gasto de Ruta", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = conceptoGasto,
                        onValueChange = { conceptoGasto = it },
                        label = { Text("Concepto (Ej. Gasolina, Comida)") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
                    )
                    OutlinedTextField(
                        value = montoGasto,
                        onValueChange = { if (it.all { char -> char.isDigit() || char == '.' }) montoGasto = it },
                        label = { Text("Monto ($)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("¿Tiene Comprobante / Ticket?", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = tieneComprobante,
                            onCheckedChange = { tieneComprobante = it }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val monto = montoGasto.toDoubleOrNull() ?: 0.0
                        if (conceptoGasto.isBlank() || monto <= 0) {
                            Toast.makeText(context, "Ingresa concepto y monto válido", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        showGastoDialog = false
                        ventasViewModel.registrarGasto(
                            concepto = conceptoGasto.trim(),
                            monto = monto,
                            tieneComprobante = tieneComprobante,
                            repartidorNombre = "Repartidor"
                        )
                        Toast.makeText(context, "Gasto registrado con éxito", Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Guardar Gasto", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showGastoDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // --- DIÁLOGO DE CONFIRMACIÓN DE ENVÍO DE CORTE ---
    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            shape = RoundedCornerShape(20.dp),
            title = { Text("¿Enviar Corte de Caja?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Estás a punto de enviar el corte de caja por un efectivo neto de $${String.format(Locale.getDefault(), "%.2f", efectivoTotalCaja)} a la administración para su validación y aprobación.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDialog = false
                        corteEnviadoEfectivo = efectivoTotalCaja
                        corteEnviadoVentas = efectivoVentas
                        corteEnviadoAbonos = abonosHoy
                        corteEnviadoCredito = creditoHoy
                        corteEnviadoGastos = totalGastosHoy
                        corteEnviadoTransacciones = ventasCount

                        ventasViewModel.finalizarYGuardarCorte(
                            efectivoVentas = efectivoVentas,
                            abonosEfectivo = abonosHoy,
                            totalGastos = totalGastosHoy,
                            efectivoTotal = efectivoTotalCaja,
                            ventasCredito = creditoHoy,
                            totalTransacciones = ventasCount,
                            onSuccess = {
                                Toast.makeText(context, "¡Corte enviado al Administrador!", Toast.LENGTH_LONG).show()
                                showTicketDialog = true
                            }
                        )
                    },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Enviar", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // --- DIÁLOGO DE TICKET / VISTA PREVIA DE IMPRESIÓN ---
    if (showTicketDialog) {
        AlertDialog(
            onDismissRequest = { },
            shape = RoundedCornerShape(20.dp),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Print, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Vista Previa del Ticket", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F8FF)), // Color blanco azulado claro estilo papel térmico
                    border = BorderStroke(1.dp, Color(0xFFB0BEC5))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("REPARTO DE AGUA CDLC", fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("COMPROBANTE DE CORTE DE CAJA", fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 11.sp, color = Color.DarkGray)
                        Spacer(Modifier.height(8.dp))
                        Text("------------------------------------", fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 11.sp, color = Color.Gray)
                        Spacer(Modifier.height(8.dp))

                        val formatoMoneda = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX"))
                        val fechaActual = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())

                        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                            Text("Fecha: $fechaActual", fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 11.sp)
                            Text("Estatus: PENDIENTE (Enviado a Admin)", fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFEF6C00))
                            Text("------------------------------------", fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 11.sp, color = Color.Gray)
                            Text("Ventas Efectivo: ${formatoMoneda.format(corteEnviadoVentas)}", fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 11.sp)
                            Text("Abonos Efectivo: ${formatoMoneda.format(corteEnviadoAbonos)}", fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 11.sp)
                            Text("Gastos de Ruta: - ${formatoMoneda.format(corteEnviadoGastos)}", fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 11.sp, color = Color(0xFFC62828))
                            Text("Ventas Crédito:  ${formatoMoneda.format(corteEnviadoCredito)}", fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 11.sp)
                            Text("Operaciones:     $corteEnviadoTransacciones", fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 11.sp)
                            Text("------------------------------------", fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 11.sp, color = Color.Gray)
                            Text("EFECTIVO NETO:", fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(formatoMoneda.format(corteEnviadoEfectivo), fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 16.sp, fontWeight = FontWeight.Black, color = Color(0xFF2E7D32))
                            Text("------------------------------------", fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 11.sp, color = Color.Gray)
                        }

                        Spacer(Modifier.height(8.dp))
                        Text("¡Corte registrado y listo para imprimir!", fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 10.sp, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, color = Color.Gray, textAlign = TextAlign.Center)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        Toast.makeText(context, "Simulando impresión de ticket térmico...", Toast.LENGTH_SHORT).show()
                        showTicketDialog = false
                        onBack()
                    },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Imprimir y Salir", fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
fun MetricItemCard(modifier: Modifier, title: String, value: String, icon: ImageVector, color: Color) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = color.copy(alpha = 0.15f),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
            Text(text = title, style = MaterialTheme.typography.labelSmall, color = Color.Gray)
        }
    }
}

@Composable
fun GastoItemCard(gasto: GastoRutaEntity) {
    val formatoMoneda = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX"))
    val fechaFormateada = remember(gasto.fecha) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(gasto.fecha))
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = gasto.concepto, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(text = fechaFormateada, style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (gasto.tieneComprobante) Color(0xFF2E7D32).copy(alpha = 0.1f) else Color(0xFFEF6C00).copy(alpha = 0.1f)
                    ) {
                        Text(
                            text = if (gasto.tieneComprobante) "Con Ticket" else "Sin Ticket (Autorizado)",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (gasto.tieneComprobante) Color(0xFF2E7D32) else Color(0xFFEF6C00),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Text(
                text = "- " + formatoMoneda.format(gasto.monto),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
                color = Color(0xFFC62828)
            )
        }
    }
}
