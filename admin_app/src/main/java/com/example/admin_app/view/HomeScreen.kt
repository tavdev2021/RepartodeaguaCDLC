package com.example.admin_app.view

import android.icu.util.Calendar
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.common.viewmodel.AuthViewModel
import com.example.admin_app.R
import com.example.admin_app.model.AccionRapida
import com.example.admin_app.view.components.AdminNetworkBadge
import com.example.common.model.AbonoFirestoreDto
import com.example.common.model.CorteCajaFirestoreDto
import com.example.common.model.GastoRutaFirestoreDto
import com.example.common.model.VentaFirestoreDto
import com.example.common.view.LoadingOverlay
import com.google.firebase.firestore.FirebaseFirestore
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Locale

@Composable
fun HomeScreen(
    authViewModel: AuthViewModel,
    onManageRoutes: () -> Unit,
    onRegisterRepartidor: () -> Unit,
    onInventario: () -> Unit,
    onManageProducts: () -> Unit,
    onCorteCaja: () -> Unit,
    onClientes: () -> Unit,
    onSettings: () -> Unit,
    onLogout: () -> Unit
) {
    val isLoading by authViewModel.isLoading.collectAsStateWithLifecycle()
    val userProfile by authViewModel.userProfile.collectAsStateWithLifecycle()
    val rutasReales by authViewModel.availableRoutes.collectAsStateWithLifecycle()

    var totalVentasHoy by remember { mutableIntStateOf(0) }
    var totalIngresosHoy by remember { mutableDoubleStateOf(0.0) }
    var routeProgressMap by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var routeIngresosMap by remember { mutableStateOf<Map<String, Double>>(emptyMap()) }

    var showUserMenu by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        authViewModel.navigationEvent.collect { event ->
            if (event is AuthViewModel.AuthEvent.NavigateToLogin) {
                onLogout()
            }
        }
    }

    LaunchedEffect(Unit) {
        val calendarStart = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val inicioHoy = calendarStart.timeInMillis

        val db = FirebaseFirestore.getInstance()

        db.collection("cortes_caja")
            .whereGreaterThanOrEqualTo("fechaCorte", inicioHoy)
            .addSnapshotListener { cortesSnapshot, _ ->
                val ultimosCortesPorRuta = mutableMapOf<String, Long>()
                cortesSnapshot?.documents?.forEach { doc ->
                    val corte = doc.toObject(CorteCajaFirestoreDto::class.java)
                    if (corte != null && corte.estado == "APROBADO") {
                        val rId = corte.routeId
                        val maxTime = ultimosCortesPorRuta[rId] ?: 0L
                        if (corte.fechaCorte > maxTime) {
                            ultimosCortesPorRuta[rId] = corte.fechaCorte
                        }
                    }
                }

                db.collection("ventas")
                    .whereGreaterThanOrEqualTo("fecha", inicioHoy)
                    .addSnapshotListener { ventasSnapshot, _ ->
                        db.collection("abonos")
                            .whereGreaterThanOrEqualTo("fecha", inicioHoy)
                            .addSnapshotListener { abonosSnapshot, _ ->
                                db.collection("gastos_ruta")
                                    .whereGreaterThanOrEqualTo("fecha", inicioHoy)
                                    .addSnapshotListener { gastosSnapshot, _ ->
                                        if (ventasSnapshot != null && abonosSnapshot != null && gastosSnapshot != null) {
                                            var ventasCountTotal = 0
                                            var ventasEfectivoTotal = 0.0
                                            var abonosTotal = 0.0
                                            var gastosTotal = 0.0

                                            val routeCounts = mutableMapOf<String, Int>()
                                            val routeIngresos = mutableMapOf<String, Double>()
                                            val routeVentasEf = mutableMapOf<String, Double>()
                                            val routeAbonos = mutableMapOf<String, Double>()
                                            val routeGastos = mutableMapOf<String, Double>()

                                            // 1. Ventas
                                            for (doc in ventasSnapshot.documents) {
                                                val venta = doc.toObject(VentaFirestoreDto::class.java)
                                                if (venta != null) {
                                                    val rId = venta.routeId
                                                    val ultimoCorteRuta = ultimosCortesPorRuta[rId] ?: inicioHoy
                                                    if (venta.fecha >= ultimoCorteRuta) {
                                                        ventasCountTotal += 1
                                                        val metodoPago = venta.metodoPago
                                                        val montoVentaEfectivo = if (metodoPago == "Crédito") 0.0 else (venta.montoPagado.takeIf { it > 0 } ?: venta.total)
                                                        ventasEfectivoTotal += montoVentaEfectivo
                                                        if (rId.isNotBlank()) {
                                                            routeCounts[rId] = (routeCounts[rId] ?: 0) + 1
                                                            routeVentasEf[rId] = (routeVentasEf[rId] ?: 0.0) + montoVentaEfectivo
                                                        }
                                                    }
                                                }
                                            }

                                            // 2. Abonos
                                            for (doc in abonosSnapshot.documents) {
                                                val abono = doc.toObject(AbonoFirestoreDto::class.java)
                                                if (abono != null) {
                                                    val rId = abono.routeId
                                                    val ultimoCorteRuta = ultimosCortesPorRuta[rId] ?: inicioHoy
                                                    if (abono.fecha >= ultimoCorteRuta) {
                                                        abonosTotal += abono.montoAbono
                                                        if (rId.isNotBlank()) {
                                                            routeAbonos[rId] = (routeAbonos[rId] ?: 0.0) + abono.montoAbono
                                                        }
                                                    }
                                                }
                                            }

                                            // 3. Gastos
                                            for (doc in gastosSnapshot.documents) {
                                                val gasto = doc.toObject(GastoRutaFirestoreDto::class.java)
                                                if (gasto != null) {
                                                    val rId = gasto.routeId
                                                    val ultimoCorteRuta = ultimosCortesPorRuta[rId] ?: inicioHoy
                                                    if (gasto.fecha >= ultimoCorteRuta) {
                                                        gastosTotal += gasto.monto
                                                        if (rId.isNotBlank()) {
                                                            routeGastos[rId] = (routeGastos[rId] ?: 0.0) + gasto.monto
                                                        }
                                                    }
                                                }
                                            }

                                            // Calcular ingresos netos por ruta
                                            val todasRutas = (routeCounts.keys + routeAbonos.keys + routeGastos.keys).toSet()
                                            todasRutas.forEach { rId ->
                                                val vEf = routeVentasEf[rId] ?: 0.0
                                                val ab = routeAbonos[rId] ?: 0.0
                                                val gs = routeGastos[rId] ?: 0.0
                                                routeIngresos[rId] = maxOf(0.0, (vEf + ab) - gs)
                                            }

                                            totalVentasHoy = ventasCountTotal
                                            totalIngresosHoy = maxOf(0.0, (ventasEfectivoTotal + abonosTotal) - gastosTotal)
                                            routeProgressMap = routeCounts
                                            routeIngresosMap = routeIngresos
                                        }
                                    }
                            }
                    }
            }
    }

    val calendar = Calendar.getInstance().time
    val dateFormat = DateFormat.getDateInstance(DateFormat.FULL).format(calendar)

    val formatoMoneda = remember(totalIngresosHoy) {
        NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX")).format(totalIngresosHoy)
    }

    val acciones = listOf(
        AccionRapida(R.drawable.nuevo_repartidor, "Nuevo Repartidor"),
        AccionRapida(R.drawable.lista_clientes, "Clientes"),
        AccionRapida(R.drawable.corte_caja, "Corte de caja"),
        AccionRapida(R.drawable.inventario, "Inventario"),
        AccionRapida(R.drawable.ruta, "Rutas"),
        AccionRapida(R.drawable.inventario, "Productos")
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        userProfile?.let { profile ->
            Box(modifier = Modifier.fillMaxSize()) {

                // --- HEADER SUPERIOR ELEGANTE CON CÍRCULOS SEMITRANSPARENTES ---
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.20f)
                        .clip(RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp))
                        .background(MaterialTheme.colorScheme.primary)
                ) {
                    // Círculo decorativo 1 (Superior derecho)
                    Box(
                        modifier = Modifier
                            .size(150.dp)
                            .align(Alignment.TopEnd)
                            .offset(x = 40.dp, y = (-30).dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                    )
                    // Círculo decorativo 2 (Inferior izquierdo)
                    Box(
                        modifier = Modifier
                            .size(110.dp)
                            .align(Alignment.BottomStart)
                            .offset(x = (-30).dp, y = 20.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 18.dp, bottom = 18.dp, start = 20.dp, end = 20.dp),
                        horizontalArrangement = Arrangement.Start,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Avatar Interactivo con Menú Desplegable (Doble Anillo y Elevación)
                        Box {
                            Surface(
                                shape = CircleShape,
                                shadowElevation = 12.dp,
                                border = BorderStroke(2.dp, Color.White),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(CircleShape)
                                    .clickable { showUserMenu = true }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .border(2.dp, Color(0xFF00E5FF), CircleShape)
                                ) {
                                    AsyncImage(
                                        model = profile.imagenUrl.ifBlank {
                                            "https://ui-avatars.com/api/?name=${profile.nombre}&size=512&background=0A2540&color=FFFFFF&bold=true&length=2"
                                        },
                                        contentDescription = "Imagen de perfil",
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = showUserMenu,
                                onDismissRequest = { showUserMenu = false },
                                shape = RoundedCornerShape(18.dp),
                                shadowElevation = 8.dp,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                ) {
                                    Text(
                                        text = profile.nombre,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = profile.role.ifBlank { "Administrador" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Medium
                                    )
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                                DropdownMenuItem(
                                    text = { Text("Configuración", fontWeight = FontWeight.SemiBold) },
                                    onClick = {
                                        showUserMenu = false
                                        onSettings()
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Settings,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                )

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f))

                                DropdownMenuItem(
                                    text = { Text("Cerrar Sesión", fontWeight = FontWeight.SemiBold, color = Color(0xFFC62828)) },
                                    onClick = {
                                        showUserMenu = false
                                        showLogoutDialog = true
                                    },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(R.drawable.logout_icon),
                                            contentDescription = null,
                                            tint = Color(0xFFC62828),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                )
                            }
                        }

                        // Diálogo de confirmación de Logout
                        if (showLogoutDialog) {
                            AlertDialog(
                                onDismissRequest = { showLogoutDialog = false },
                                shape = RoundedCornerShape(20.dp),
                                title = { Text("¿Cerrar Sesión?", fontWeight = FontWeight.Bold) },
                                text = { Text("¿Estás seguro de que deseas salir de tu cuenta?") },
                                confirmButton = {
                                    Button(
                                        onClick = {
                                            showLogoutDialog = false
                                            authViewModel.logout()
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828))
                                    ) {
                                        Text("Aceptar", fontWeight = FontWeight.Bold)
                                    }
                                },
                                dismissButton = {
                                    TextButton(onClick = { showLogoutDialog = false }) {
                                        Text("Cancelar")
                                    }
                                }
                            )
                        }

                        Column(
                            modifier = Modifier.padding(start = 12.dp),
                            horizontalAlignment = Alignment.Start,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "Hola, ${profile.nombre.split(" ").firstOrNull() ?: "Admin"}",
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                ),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Text(
                                text = profile.role.ifBlank { "Administrador" },
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                            )
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        AdminNetworkBadge(modifier = Modifier.padding(end = 4.dp))
                    }
                }

                // --- TARJETA CONTENEDORA INFERIOR ---
                Card(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .fillMaxHeight(0.85f),
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 64.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        item {
                            Text(
                                text = dateFormat,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Light,
                                    fontSize = 15.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // 1. TARJETAS DE INDICADORES (KPIs GLOBALES)
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                MetricCard(
                                    modifier = Modifier.weight(1f),
                                    title = "Ventas Hoy",
                                    value = totalVentasHoy.toString(),
                                    trend = "Todas las rutas",
                                    isPositive = true,
                                    icon = R.drawable.water_drop
                                )
                                MetricCard(
                                    modifier = Modifier.weight(1f),
                                    title = "Ingresos",
                                    value = formatoMoneda,
                                    trend = "Efectivo Neto Total",
                                    isPositive = true,
                                    icon = R.drawable.money_range
                                )
                            }
                        }

                        // 2. SECCIÓN: GESTIÓN RÁPIDA (2 FILAS DE 3 TARJETAS)
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "Gestión Rápida",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )

                                val filasAcciones = acciones.chunked(3)
                                filasAcciones.forEach { fila ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        fila.forEach { accion ->
                                            Box(modifier = Modifier.weight(1f)) {
                                                QuickActionCard(accion) {
                                                    when (accion.text) {
                                                        "Nuevo Repartidor" -> onRegisterRepartidor()
                                                        "Rutas" -> onManageRoutes()
                                                        "Inventario" -> onInventario()
                                                        "Productos" -> onManageProducts()
                                                        "Corte de caja" -> onCorteCaja()
                                                        "Clientes" -> onClientes()
                                                    }
                                                }
                                            }
                                        }
                                        repeat(3 - fila.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }

                        // 3. SECCIÓN: DESGLOSE Y AVANCE POR RUTA
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "Desglose por Ruta",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )

                                if (rutasReales.isEmpty()) {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                    ) {
                                        Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                                            Text(
                                                "No hay rutas disponibles",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = Color.Gray
                                            )
                                        }
                                    }
                                } else {
                                    rutasReales.forEach { ruta ->
                                        val ventasRuta = routeProgressMap[ruta.id] ?: 0
                                        val ingresosRuta = routeIngresosMap[ruta.id] ?: 0.0
                                        RouteDetailCard(ruta.nombre, ventasRuta, ingresosRuta)
                                    }
                                }
                            }
                        }

                        // Espacio de respiro inferior
                        item {
                            Spacer(Modifier.height(32.dp))
                        }
                    }
                }
            }
        }

        LoadingOverlay(
            visible = isLoading,
            message = stringResource(R.string.loading_cerrar_sesion)
        )
    }
}

// --- SUB-COMPONENTES ESTILIZADOS ---

@Composable
fun MetricCard(modifier: Modifier, title: String, value: String, trend: String, isPositive: Boolean, icon: Int) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Image(
                            painter = painterResource(icon),
                            contentDescription = null,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Text(
                    text = trend,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isPositive) Color(0xFF2E7D32) else Color.Red,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(Modifier.height(12.dp))

            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(Modifier.height(2.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = Color.Gray
            )
        }
    }
}

@Composable
fun RouteDetailCard(name: String, ventasCount: Int, ingresosNetos: Double) {
    val formatoMoneda = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX"))
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "$ventasCount ventas",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Efectivo Neto en Ruta:", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                Text(
                    text = formatoMoneda.format(ingresosNetos),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF2E7D32)
                )
            }
        }
    }
}

@Composable
fun QuickActionCard(accion: AccionRapida, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .size(110.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(accion.icon),
                contentDescription = null,
                modifier = Modifier.size(48.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = accion.text,
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}
