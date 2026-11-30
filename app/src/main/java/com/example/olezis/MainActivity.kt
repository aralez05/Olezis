package com.example.olezis

import android.annotation.SuppressLint
import android.net.Uri
import android.os.Bundle
import android.view.MotionEvent
import android.view.ViewGroup
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel

private val ArgusBg = Color(0xFF141417)
private val ArgusCard = Color(0xFF1E1E24)
private val ArgusBorder = Color(0xFF2E2E38)
private val ColorCpu = Color(0xFF38BDF8)
private val ColorRam = Color(0xFFA855F7)
private val ColorDisk = Color(0xFFF59E0B)
private val ColorNet = Color(0xFF10B981)
private val ColorGpu = Color(0xFFF43F5E)

data class NavCategory(
    val id: String,
    val label: String,
    val emoji: String,
    val subTabIds: List<String>
)

data class SubTabItem(
    val id: String,
    val label: String,
    val emoji: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = ArgusBg,
                    surface = ArgusCard
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = ArgusBg) {
                    val vm: HomelabViewModel = viewModel()
                    if (vm.apiKey.isBlank()) {
                        LoginScreen(vm = vm)
                    } else {
                        HomelabScreen(vm = vm)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomelabScreen(vm: HomelabViewModel = viewModel()) {
    val allCategories = listOf(
        NavCategory("servidores", "Servidores", "🖥️", listOf("monitor", "servicios", "consola", "vnc")),
        NavCategory("chat", "Chat", "💬", listOf("chat")),
        NavCategory("media", "Media", "🎬", listOf("kavita"))
    )

    val serverSubTabs = listOf(
        SubTabItem("monitor", "Monitor", "📊"),
        SubTabItem("servicios", "Servicios", "⚙️"),
        SubTabItem("consola", "Consola", ">_"),
        SubTabItem("vnc", "VNC", "🖥️")
    )

    // Filtra las 3 categorías principales según los permisos de vm.allowedTabs
    val visibleCategories = remember(vm.allowedTabs) {
        allCategories.filter { cat ->
            cat.subTabIds.any { it in vm.allowedTabs }
        }.ifEmpty { listOf(allCategories.first()) }
    }

    // Filtra las sub-pestañas dentro de "Servidores"
    val visibleServerSubTabs = remember(vm.allowedTabs) {
        serverSubTabs.filter { it.id in vm.allowedTabs }.ifEmpty { listOf(serverSubTabs.first()) }
    }

    var selectedCategoryId by remember { mutableStateOf(visibleCategories.first().id) }
    var selectedServerSubTabId by remember { mutableStateOf(visibleServerSubTabs.first().id) }
    var selectedMediaSubTab by remember { mutableStateOf("videos") }

    // Ajusta selección si cambias de usuario
    LaunchedEffect(visibleCategories) {
        if (visibleCategories.none { it.id == selectedCategoryId }) {
            selectedCategoryId = visibleCategories.first().id
        }
    }
    LaunchedEffect(visibleServerSubTabs) {
        if (visibleServerSubTabs.none { it.id == selectedServerSubTabId }) {
            selectedServerSubTabId = visibleServerSubTabs.first().id
        }
    }

    // Calcula cuál pantalla real mostrar
    val activeScreenId = when (selectedCategoryId) {
        "servidores" -> selectedServerSubTabId
        "chat" -> "chat"
        "media" -> if (selectedMediaSubTab == "videos") "videos" else "kavita"
        else -> "monitor"
    }

    var showSettingsDialog by remember { mutableStateOf(vm.apiKey.isBlank()) }
    var showShutdownDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboardManager = LocalClipboardManager.current

    LaunchedEffect(vm.snackbarMessage) {
        vm.snackbarMessage?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearSnackbar()
        }
    }

    LaunchedEffect(activeScreenId) {
        if (activeScreenId == "kavita") vm.refreshKavitaFiles()
    }

    Scaffold(
        containerColor = ArgusBg,
        topBar = {
            Column(modifier = Modifier.background(ArgusBg)) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = ArgusBg),
                    title = {
                        val titleText = when (selectedCategoryId) {
                            "servidores" -> "Servidores"
                            "chat" -> "Workspace Chat"
                            "media" -> if (selectedMediaSubTab == "videos") "Media • Videos" else "Media • Kavita"
                            else -> "Homelab Control"
                        }
                        Text(titleText, fontWeight = FontWeight.Bold)
                    },
                    actions = {
                        IconButton(onClick = {
                            vm.refreshStatus()
                            if (activeScreenId == "kavita") vm.refreshKavitaFiles()
                        }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Actualizar")
                        }
                        IconButton(onClick = { showSettingsDialog = true }) {
                            Icon(Icons.Default.Settings, contentDescription = "Ajustes")
                        }
                        IconButton(onClick = { showLogoutDialog = true }) {
                            Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Cerrar sesión")
                        }
                    }
                )

                // Sub-menú horizontal solo cuando estás dentro de "Servidores"
                if (selectedCategoryId == "servidores" && visibleServerSubTabs.size > 1) {
                    val selectedIndex = visibleServerSubTabs
                        .indexOfFirst { it.id == selectedServerSubTabId }
                        .coerceAtLeast(0)

                    PrimaryScrollableTabRow(
                        selectedTabIndex = selectedIndex,
                        containerColor = ArgusCard,
                        contentColor = ColorCpu,
                        edgePadding = 12.dp,
                        divider = { HorizontalDivider(color = ArgusBorder) }
                    ) {
                        visibleServerSubTabs.forEach { sub ->
                            val isSelected = sub.id == selectedServerSubTabId
                            Tab(
                                selected = isSelected,
                                onClick = { selectedServerSubTabId = sub.id },
                                text = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(sub.emoji, fontSize = 13.sp)
                                        Text(
                                            text = sub.label,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected) Color.White else Color.Gray,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            )
                        }
                    }
                }

                // Sub-menú horizontal solo cuando estás dentro de "Media"
                if (selectedCategoryId == "media") {
                    PrimaryTabRow(
                        selectedTabIndex = if (selectedMediaSubTab == "videos") 0 else 1,
                        containerColor = ArgusCard,
                        contentColor = ColorCpu,
                        divider = { HorizontalDivider(color = ArgusBorder) }
                    ) {
                        Tab(
                            selected = selectedMediaSubTab == "videos",
                            onClick = { selectedMediaSubTab = "videos" },
                            text = {
                                Text(
                                    text = "🎬 Videos y Series",
                                    fontSize = 13.sp,
                                    fontWeight = if (selectedMediaSubTab == "videos") FontWeight.Bold else FontWeight.Normal,
                                    color = if (selectedMediaSubTab == "videos") Color.White else Color.Gray
                                )
                            }
                        )
                        Tab(
                            selected = selectedMediaSubTab == "kavita",
                            onClick = { selectedMediaSubTab = "kavita" },
                            text = {
                                Text(
                                    text = "📚 Kavita",
                                    fontSize = 13.sp,
                                    fontWeight = if (selectedMediaSubTab == "kavita") FontWeight.Bold else FontWeight.Normal,
                                    color = if (selectedMediaSubTab == "kavita") Color.White else Color.Gray
                                )
                            }
                        )
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar(containerColor = ArgusCard) {
                visibleCategories.forEach { cat ->
                    NavigationBarItem(
                        selected = selectedCategoryId == cat.id,
                        onClick = { selectedCategoryId = cat.id },
                        icon = { Text(cat.emoji, fontSize = 18.sp) },
                        label = {
                            Text(
                                text = cat.label,
                                maxLines = 1,
                                fontSize = 12.sp,
                                fontWeight = if (selectedCategoryId == cat.id) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        val isFullBleedWeb = activeScreenId == "chat" || activeScreenId == "videos"
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = if (isFullBleedWeb) 0.dp else 14.dp)
        ) {
            vm.errorMessage?.let { err ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (isFullBleedWeb) 14.dp else 0.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            when (activeScreenId) {
                "monitor" -> ArgusPerformanceTab(vm = vm)
                "servicios" -> ServersTab(vm = vm, onRequestShutdownTorre = { showShutdownDialog = true })
                "consola" -> ConsoleTab(vm = vm)
                "vnc" -> DesktopsTab(vm = vm)
                "videos" -> VideosTab(vm = vm)
                "kavita" -> KavitaTab(vm = vm)
                "chat" -> ChatTab(vm = vm)
            }
        }
    }

    if (showSettingsDialog) {
        ConfigDialog(
            currentUrl = vm.baseUrl,
            currentUser = vm.currentUser,
            allowedTabs = vm.allowedTabs,
            appVersion = vm.getCurrentAppVersion(),
            isCheckingUpdate = vm.isCheckingUpdate,
            onCheckUpdates = { vm.checkForUpdates(silent = false) },
            onDismiss = { showSettingsDialog = false },
            onLogin = { url, user, pass, onResult ->
                vm.loginWithUser(url, user, pass, onResult)
            }
        )
    }

    if (showShutdownDialog) {
        AlertDialog(
            onDismissRequest = { showShutdownDialog = false },
            title = { Text("¿Apagar ARCH-2?") },
            text = { Text("Se guardará el mundo de Minecraft de forma segura antes de apagar la torre.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showShutdownDialog = false
                        vm.toggleService("torre", false)
                    }
                ) { Text("Apagar torre") }
            },
            dismissButton = {
                TextButton(onClick = { showShutdownDialog = false }) { Text("Cancelar") }
            }
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Cerrar sesión") },
            text = { Text("¿Salir de la cuenta de ${vm.currentUser} para iniciar sesión con otro usuario?") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showLogoutDialog = false
                        vm.logout()
                    }
                ) { Text("Cerrar sesión") }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) { Text("Cancelar") }
            }
        )
    }

    // Diálogo de TigerVNC con botones separados para cada comando del mensaje
    vm.vncInstructions?.let { instructions ->
        var copiedLabel by remember(instructions) { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { vm.clearVncInstructions() },
            title = { Text("Conexión TigerVNC") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SelectionContainer {
                        Text(
                            text = instructions,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp
                        )
                    }

                    vm.vncSshCommand?.let { sshCmd ->
                        FilledTonalButton(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                clipboardManager.setText(AnnotatedString(sshCmd))
                                copiedLabel = "Comando SSH copiado"
                            }
                        ) {
                            Text("Copiar comando SSH")
                        }
                    }

                    vm.vncAddress?.let { addr ->
                        FilledTonalButton(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                clipboardManager.setText(AnnotatedString(addr))
                                copiedLabel = "Dirección $addr copiada"
                            }
                        ) {
                            Text("Copiar dirección ($addr)")
                        }
                    }

                    OutlinedButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            clipboardManager.setText(AnnotatedString(instructions))
                            copiedLabel = "Mensaje completo copiado"
                        }
                    ) {
                        Text("Copiar todo el mensaje")
                    }

                    copiedLabel?.let { label ->
                        Text(
                            text = "✓ $label",
                            color = ColorNet,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = { vm.clearVncInstructions() }) {
                    Text("Listo")
                }
            }
        )
    }

    // Diálogo automático de nueva actualización en GitHub
    vm.availableUpdate?.let { update ->
        val progress = vm.updateDownloadProgress
        val isReadyToInstall = vm.downloadedApkFile != null
        AlertDialog(
            onDismissRequest = { vm.dismissUpdateDialog() },
            title = { Text("Actualización disponible (v${update.version})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = update.notes.ifBlank { "Nueva versión disponible para Olezis." },
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (progress != null) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "Descargando APK... ${(progress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = ColorCpu
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = progress == null,
                    onClick = { vm.downloadAndInstallUpdate(update) }
                ) {
                    Text(
                        when {
                            progress != null -> "Descargando..."
                            isReadyToInstall -> "Instalar ahora"
                            else -> "Descargar e instalar"
                        }
                    )
                }
            },
            dismissButton = {
                if (progress == null) {
                    TextButton(onClick = { vm.dismissUpdateDialog() }) {
                        Text("Más tarde")
                    }
                }
            }
        )
    }
}

// ==========================================
// PESTAÑA 1: RENDIMIENTO VERTICAL ESTILO ARGUS
// ==========================================
@Composable
fun ArgusPerformanceTab(vm: HomelabViewModel) {
    var selectedHost by remember { mutableIntStateOf(0) }

    val base = vm.status?.archbase
    val torre = vm.status?.arch2
    val isTorre = selectedHost == 1
    val history = if (isTorre) vm.torreHistory else vm.baseHistory

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HostSelectorCard(
                title = "ArchBase",
                subtitle = "512 GB • ${base?.cpu_percent ?: 0}% CPU",
                online = base?.online == true,
                selected = selectedHost == 0,
                modifier = Modifier.weight(1f),
                onClick = { selectedHost = 0 }
            )
            HostSelectorCard(
                title = "ARCH-2",
                subtitle = if (torre?.online == true) "160 GB • ${torre.cpu_percent}% CPU" else "Apagada",
                online = torre?.online == true,
                selected = selectedHost == 1,
                modifier = Modifier.weight(1f),
                onClick = { selectedHost = 1 }
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 4.dp, bottom = 18.dp)
        ) {
            item {
                val pct = if (isTorre) torre?.cpu_percent ?: 0 else base?.cpu_percent ?: 0
                val ghz = if (isTorre) torre?.cpu_ghz ?: 0.0 else base?.cpu_ghz ?: 0.0
                val cores = if (isTorre) torre?.cpu_cores ?: 4 else base?.cpu_cores ?: 2
                ArgusChartSectionCard(
                    title = "CPU",
                    subtitle = if (isTorre) "Procesador Principal (ARCH-2)" else "AMD A6-4400M APU (ArchBase)",
                    bigValue = "$pct%",
                    points = history.cpu,
                    accent = ColorCpu,
                    stats = listOf(
                        "Utilización" to "$pct%",
                        "Velocidad" to "$ghz GHz",
                        "Núcleos lógicos" to "$cores",
                        "Estado" to if (!isTorre || torre?.online == true) "En línea" else "Apagado"
                    )
                )
            }

            item {
                val used = if (isTorre) torre?.ram_used_mb ?: 0 else base?.ram_used_mb ?: 0
                val total = if (isTorre) torre?.ram_total_mb ?: 16384 else base?.ram_total_mb ?: 7399
                val pct = ((used.toFloat() / total.coerceAtLeast(1)) * 100).toInt()
                ArgusChartSectionCard(
                    title = "Memoria RAM",
                    subtitle = if (isTorre) "16 GB DDR4 (ARCH-2)" else "7.2 GB DDR3 (ArchBase)",
                    bigValue = "$pct%",
                    points = history.ram,
                    accent = ColorRam,
                    stats = listOf(
                        "En uso" to "$used MB (${String.format("%.1f", used / 1024f)} GB)",
                        "Disponible" to "${(total - used).coerceAtLeast(0)} MB",
                        "Total instalado" to "$total MB",
                        "Uso porcentual" to "$pct%"
                    )
                )
            }

            item {
                val partitions = if (isTorre) torre?.partitions.orEmpty() else base?.partitions.orEmpty()
                ArgusDisksCard(
                    serverLabel = if (isTorre) "ARCH-2 (Disco 160 GB + Unidades)" else "ArchBase (Disco 512 GB + Unidades)",
                    partitions = partitions
                )
            }

            item {
                val rx = if (isTorre) torre?.net_rx_kbps ?: 0.0 else base?.net_rx_kbps ?: 0.0
                val tx = if (isTorre) torre?.net_tx_kbps ?: 0.0 else base?.net_tx_kbps ?: 0.0
                ArgusChartSectionCard(
                    title = "Red & Tailscale",
                    subtitle = if (isTorre) "Enlace Gigabit interno" else "Interfaz tailscale0",
                    bigValue = "$rx KB/s",
                    points = history.net,
                    accent = ColorNet,
                    stats = listOf(
                        "Recepción (RX)" to "$rx KB/s",
                        "Envío (TX)" to "$tx KB/s",
                        "Túnel Minecraft" to if (base?.tunnel_mc == true) "Activo" else "Inactivo",
                        "Túnel IA" to if (base?.tunnel_ia == true) "Activo" else "Inactivo"
                    )
                )
            }

            if (isTorre) {
                item {
                    val st = torre?.gpu_state ?: "auto"
                    val temp = torre?.gpu_temp_c ?: 0
                    val mod = torre?.modelo_activo?.ifBlank { "Ninguno en VRAM" } ?: "Ninguno en VRAM"
                    ArgusChartSectionCard(
                        title = "GPU 0",
                        subtitle = "AMD Radeon RX 550 / RX 560",
                        bigValue = if (st == "on") "ACTIVA" else "AUTO",
                        points = history.gpu,
                        accent = ColorGpu,
                        stats = listOf(
                            "Energía PCIe" to st.uppercase(),
                            "Temperatura" to if (temp > 0) "$temp °C" else "Suspendida",
                            "Backend" to "Vulkan (amdgpu)",
                            "Modelo Ollama" to mod
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun ArgusChartSectionCard(
    title: String,
    subtitle: String,
    bigValue: String,
    points: List<Float>,
    accent: Color,
    stats: List<Pair<String, String>>
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = ArgusCard),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ArgusBorder, RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                }
                Text(bigValue, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = accent)
            }

            ArgusLineChart(
                points = points,
                accent = accent,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(145.dp)
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("90 segundos", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                Text("Ahora", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
            }

            HorizontalDivider(color = ArgusBorder)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (row in stats.chunked(2)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        for ((k, v) in row) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(k, style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                                Text(v, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ArgusDisksCard(
    serverLabel: String,
    partitions: List<DiskPartition>
) {
    val totalSumGb = partitions.sumOf { it.total_gb }
    val usedSumGb = partitions.sumOf { it.used_gb }

    Card(
        colors = CardDefaults.cardColors(containerColor = ArgusCard),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ArgusBorder, RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Discos y Particiones", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(serverLabel, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                }
                Text(
                    text = "${String.format("%.0f", totalSumGb)} GB",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = ColorDisk
                )
            }

            if (partitions.isEmpty()) {
                Text(
                    text = "Sin particiones detectadas (servidor apagado o sin datos).",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray
                )
            } else {
                partitions.forEachIndexed { index, part ->
                    if (index > 0) {
                        HorizontalDivider(color = ArgusBorder.copy(alpha = 0.6f))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = part.mountpoint,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "${part.device} • ${part.fstype}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.Gray
                                )
                            }
                            Text(
                                text = "${part.percent}%",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = ColorDisk
                            )
                        }

                        LinearProgressIndicator(
                            progress = { (part.percent / 100f).coerceIn(0f, 1f) },
                            color = ColorDisk,
                            trackColor = Color(0xFF121216),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Usado: ${part.used_gb} GB", style = MaterialTheme.typography.labelSmall, color = Color.LightGray)
                            Text("Libre: ${part.avail_gb} GB", style = MaterialTheme.typography.labelSmall, color = ColorNet)
                            Text("Total: ${part.total_gb} GB", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                        }
                    }
                }

                HorizontalDivider(color = ArgusBorder)
                Text(
                    text = "Total combinado en particiones montadas: ${String.format("%.1f", usedSumGb)} GB usados de ${String.format("%.1f", totalSumGb)} GB",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Gray
                )
            }
        }
    }
}

@Composable
fun HostSelectorCard(
    title: String,
    subtitle: String,
    online: Boolean,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val borderCol = if (selected) ColorCpu else ArgusBorder
    Card(
        colors = CardDefaults.cardColors(containerColor = if (selected) Color(0xFF23252E) else ArgusCard),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .border(1.5.dp, borderCol, RoundedCornerShape(12.dp))
            .clickable { onClick() }
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                StatusBadge(online = online, textOn = "ON", textOff = "OFF")
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color.Gray, maxLines = 1)
        }
    }
}

@Composable
fun ArgusLineChart(
    points: List<Float>,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF121216))
            .border(1.dp, ArgusBorder, RoundedCornerShape(8.dp))
    ) {
        val w = size.width
        val h = size.height

        val gridColor = Color(0xFF262630)
        for (i in 1..3) {
            val y = h * (i / 4f)
            drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
        }
        for (i in 1..5) {
            val x = w * (i / 6f)
            drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
        }

        if (points.size < 2) return@Canvas
        val stepX = w / (points.size - 1).coerceAtLeast(1)
        val linePath = Path()
        val fillPath = Path()

        points.forEachIndexed { idx, value ->
            val x = idx * stepX
            val y = h - (value.coerceIn(0f, 100f) / 100f) * h
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, h)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(w, h)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(listOf(accent.copy(alpha = 0.30f), Color.Transparent))
        )
        drawPath(
            path = linePath,
            color = accent,
            style = Stroke(width = 3f)
        )
    }
}

// ==========================================
// PESTAÑA 2: INTERRUPTORES DE SERVICIOS
// ==========================================
@Composable
fun ServersTab(vm: HomelabViewModel, onRequestShutdownTorre: () -> Unit) {
    val st = vm.status
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 8.dp)
    ) {
        item {
            val base = st?.archbase
            Card(
                colors = CardDefaults.cardColors(containerColor = ArgusCard),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("ArchBase (Puente)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        StatusBadge(online = base?.online == true, textOn = "En línea", textOff = "Sin red")
                    }
                    ServiceSwitchRow(
                        title = "Escritorio ArchBase (VNC :5901)",
                        subtitle = "Entorno gráfico ligero XFCE",
                        checked = base?.escritorio_activo == true,
                        isLoading = vm.loadingService == "escritorio_base",
                        enabled = base?.online == true && vm.loadingService == null,
                        onCheckedChange = { vm.toggleService("escritorio_base", it) }
                    )
                }
            }
        }

        item {
            val torre = st?.arch2
            val torreOnline = torre?.online == true
            Card(
                colors = CardDefaults.cardColors(containerColor = ArgusCard),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("ARCH-2 (Torre)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        StatusBadge(online = torreOnline, textOn = "En línea", textOff = "Apagada")
                    }

                    ServiceSwitchRow(
                        title = "Servidor Minecraft (NeoForge)",
                        subtitle = "Puerto 25565 • Guardado automático al apagar",
                        checked = torre?.minecraft_activo == true,
                        isLoading = vm.loadingService == "minecraft",
                        enabled = torreOnline && vm.loadingService == null,
                        onCheckedChange = { vm.toggleService("minecraft", it) }
                    )

                    val modeloText = if (!torre?.modelo_activo.isNullOrBlank()) {
                        "En VRAM: ${torre?.modelo_activo}"
                    } else {
                        "Ollama + Open WebUI (:8080)"
                    }
                    ServiceSwitchRow(
                        title = "Inteligencia Artificial Local",
                        subtitle = modeloText,
                        checked = torre?.ia_activa == true,
                        isLoading = vm.loadingService == "ia",
                        enabled = torreOnline && vm.loadingService == null,
                        onCheckedChange = { vm.toggleService("ia", it) }
                    )

                    ServiceSwitchRow(
                        title = "Escritorio Torre (VNC :5902)",
                        subtitle = "Libera ~400 MB de RAM al apagar",
                        checked = torre?.escritorio_activo == true,
                        isLoading = vm.loadingService == "escritorio_torre",
                        enabled = torreOnline && vm.loadingService == null,
                        onCheckedChange = { vm.toggleService("escritorio_torre", it) }
                    )

                    if (torreOnline) {
                        Button(
                            onClick = onRequestShutdownTorre,
                            enabled = vm.loadingService == null,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Apagar ARCH-2 de forma segura")
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// PESTAÑA 3: CONSOLA MULTI-PERFIL SSH
// ==========================================
@Composable
fun ConsoleTab(vm: HomelabViewModel) {
    var targetHost by remember { mutableStateOf("archbase") }
    var username by remember { mutableStateOf(vm.currentUser.ifBlank { "usuario" }) }
    var commandInput by remember { mutableStateOf("") }
    var hideInput by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    LaunchedEffect(vm.terminalOutput) {
        scrollState.animateScrollTo(scrollState.maxValue)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = targetHost == "archbase",
                onClick = {
                    targetHost = "archbase"
                    if (username == "archbase") username = vm.currentUser.ifBlank { "usuario" }
                },
                label = { Text("ArchBase") }
            )
            FilterChip(
                selected = targetHost == "arch2",
                onClick = {
                    targetHost = "arch2"
                    if (username == vm.currentUser || username == "mcuser") username = "archbase"
                },
                label = { Text("ARCH-2") }
            )
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text("Usuario / Perfil") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!vm.isTerminalConnected) {
                Button(onClick = { vm.connectTerminal(targetHost, username) }) {
                    Text("Conectar")
                }
            } else {
                OutlinedButton(onClick = { vm.disconnectTerminal() }) {
                    Text("Desconectar")
                }
            }
            FilledTonalButton(onClick = { vm.sendTerminalRaw("\u0003") }, enabled = vm.isTerminalConnected) {
                Text("Ctrl+C")
            }
            FilledTonalButton(onClick = { vm.sendTerminalRaw("\u0002d") }, enabled = vm.isTerminalConnected) {
                Text("Salir tmux")
            }
            FilledTonalButton(onClick = { vm.sendTerminalRaw("\t") }, enabled = vm.isTerminalConnected) {
                Text("Tab")
            }
            TextButton(onClick = { vm.clearTerminalScreen() }) {
                Text("Limpiar")
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF0A0A0D))
                .border(1.dp, ArgusBorder, RoundedCornerShape(10.dp))
                .padding(10.dp)
        ) {
            Text(
                text = vm.terminalOutput,
                color = Color(0xFF4ADE80),
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedTextField(
                value = commandInput,
                onValueChange = { commandInput = it },
                placeholder = { Text(if (hideInput) "Escribe contraseña..." else "Escribe comando (ej. ls, prender-mc)...") },
                singleLine = true,
                visualTransformation = if (hideInput) PasswordVisualTransformation() else VisualTransformation.None,
                trailingIcon = {
                    TextButton(onClick = { hideInput = !hideInput }) {
                        Text(if (hideInput) "Ver" else "Clave", fontSize = 11.sp)
                    }
                },
                modifier = Modifier.weight(1f)
            )
            FilledIconButton(
                enabled = vm.isTerminalConnected,
                onClick = {
                    vm.sendTerminalRaw(commandInput + "\n")
                    commandInput = ""
                    hideInput = false
                }
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = "Enviar")
            }
        }
    }
}

// ==========================================
// PESTAÑA 4: ESCRITORIOS REMOTOS (noVNC)
// ==========================================
@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
fun DesktopsTab(vm: HomelabViewModel) {
    var selectedHost by remember { mutableStateOf("archbase") }
    var reloadNonce by remember { mutableIntStateOf(0) }

    val isTorre = selectedHost == "arch2"
    val isHostOnline = if (isTorre) vm.status?.arch2?.online == true else vm.status?.archbase?.online == true
    val isVncActive = if (isTorre) vm.status?.arch2?.escritorio_activo == true else vm.status?.archbase?.escritorio_activo == true
    val serviceKey = if (isTorre) "escritorio_torre" else "escritorio_base"
    val isToggling = vm.loadingService == serviceKey

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = !isTorre,
                onClick = { selectedHost = "archbase" },
                label = { Text("ArchBase (${vm.currentUser})") }
            )
            FilterChip(
                selected = isTorre,
                onClick = { selectedHost = "arch2" },
                label = { Text("ARCH-2 (${vm.currentUser})") }
            )
            Spacer(modifier = Modifier.weight(1f))
            if (isVncActive) {
                FilledTonalButton(onClick = { reloadNonce++ }) {
                    Text("Recargar", fontSize = 12.sp)
                }
            }
        }

        if (vm.apiKey.isBlank()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Inicia sesión en los ajustes superiores.", color = Color.Gray)
            }
        } else if (!isHostOnline) {
            Card(
                colors = CardDefaults.cardColors(containerColor = ArgusCard),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isTorre) "ARCH-2 está apagada" else "ArchBase sin conexión",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Enciende el equipo primero para poder iniciar su escritorio virtual.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray
                    )
                }
            }
        } else if (!isVncActive) {
            Card(
                colors = CardDefaults.cardColors(containerColor = ArgusCard),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Escritorio XFCE apagado en ${if (isTorre) "ARCH-2" else "ArchBase"}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "El entorno gráfico está detenido para ahorrar ~400 MB de RAM. Enciéndelo para conectarte con noVNC.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray
                    )
                    Button(
                        onClick = { vm.toggleService(serviceKey, true) },
                        enabled = !isToggling,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isToggling) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Encendiendo escritorio...")
                        } else {
                            Text("Encender escritorio virtual")
                        }
                    }
                }
            }
        } else {
            val cleanBase = vm.baseUrl.trimEnd('/')
            val encodedKey = Uri.encode(vm.apiKey)
            val vncUrl = "$cleanBase/novnc/vnc.html?autoconnect=true&resize=scale&path=ws/vnc/$encodedKey/$selectedHost"
            val loadSignature = "$vncUrl#$reloadNonce"

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF0A0A0D))
                    .border(1.dp, ArgusBorder, RoundedCornerShape(12.dp))
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context ->
                        WebView(context).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            isFocusable = true
                            isFocusableInTouchMode = true
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            settings.builtInZoomControls = true
                            settings.displayZoomControls = false
                            settings.cacheMode = WebSettings.LOAD_DEFAULT
                            webViewClient = WebViewClient()
                            webChromeClient = WebChromeClient()
                            setOnTouchListener { v, event ->
                                if (event.action == MotionEvent.ACTION_DOWN) {
                                    v.requestFocus()
                                }
                                false
                            }
                            tag = loadSignature
                            loadUrl(vncUrl)
                        }
                    },
                    update = { webView ->
                        if (webView.tag != loadSignature) {
                            webView.tag = loadSignature
                            webView.loadUrl(vncUrl)
                        }
                    }
                )
            }
        }
    }
}

// ==========================================
// PESTAÑA 5: VIDEOS Y SERIES (ARCHBASE CINEMA)
// ==========================================
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun VideosTab(vm: HomelabViewModel) {
    val videoUrl = remember(vm.baseUrl, vm.apiKey) {
        "${vm.baseUrl.trimEnd('/')}/videos?key=${Uri.encode(vm.apiKey)}"
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(android.graphics.Color.parseColor("#0B0F19"))
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                webViewClient = WebViewClient()
                webChromeClient = WebChromeClient()
                loadUrl(videoUrl)
            }
        },
        update = { view ->
            if (view.url != videoUrl) {
                view.loadUrl(videoUrl)
            }
        }
    )
}

// ==========================================
// PESTAÑA 6: BIBLIOTECA KAVITA
// ==========================================
@Composable
fun KavitaTab(vm: HomelabViewModel) {
    var searchQuery by remember { mutableStateOf("") }
    val filtered = remember(vm.kavitaFiles, searchQuery) {
        if (searchQuery.isBlank()) vm.kavitaFiles
        else vm.kavitaFiles.filter {
            it.nombre.contains(searchQuery, ignoreCase = true) ||
                    it.biblioteca.contains(searchQuery, ignoreCase = true)
        }
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            placeholder = { Text("Buscar libro o manga en Kavita...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Limpiar")
                    }
                }
            },
            singleLine = true
        )

        if (vm.isLoadingFiles) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        if (filtered.isEmpty() && !vm.isLoadingFiles) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No se encontraron archivos en Kavita.", color = Color.Gray)
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(filtered) { file ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = ArgusCard),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(file.nombre, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("${file.extension} • ${file.tamano_mb} MB • ${file.biblioteca}", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                            }
                            FilledTonalButton(onClick = { vm.downloadKavitaFile(file) }) {
                                Text("Bajar")
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// PESTAÑA 7: CHAT INTERNO ARCHBASE WORKSPACE
// ==========================================
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ChatTab(vm: HomelabViewModel) {
    val chatUrl = remember(vm.baseUrl) {
        "${vm.baseUrl.trimEnd('/')}/chat"
    }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var fileUploadCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        fileUploadCallback?.onReceiveValue(if (uri != null) arrayOf(uri) else null)
        fileUploadCallback = null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F172A))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF090D16))
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "ArchBase Workspace • ${vm.currentUser}",
                color = Color(0xFF94A3B8),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
            IconButton(
                onClick = { webViewRef?.reload() },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Recargar chat",
                    tint = Color(0xFF94A3B8),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f),
            factory = { context ->
                WebView(context).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(android.graphics.Color.parseColor("#111827"))
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = true
                    settings.cacheMode = WebSettings.LOAD_DEFAULT

                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            val safeKey = vm.apiKey.replace("'", "\\'")
                            val safeUser = vm.currentUser.replace("'", "\\'")
                            val js = """
                                (function() {
                                    if (localStorage.getItem('hl_chat_key') !== '$safeKey') {
                                        localStorage.setItem('hl_chat_key', '$safeKey');
                                        localStorage.setItem('hl_chat_user', '$safeUser');
                                        location.reload();
                                    }
                                })();
                            """.trimIndent()
                            view?.evaluateJavascript(js, null)
                        }
                    }

                    webChromeClient = object : WebChromeClient() {
                        override fun onShowFileChooser(
                            webView: WebView?,
                            filePathCallback: ValueCallback<Array<Uri>>?,
                            fileChooserParams: FileChooserParams?
                        ): Boolean {
                            fileUploadCallback?.onReceiveValue(null)
                            fileUploadCallback = filePathCallback
                            filePickerLauncher.launch("image/*")
                            return true
                        }
                    }

                    webViewRef = this
                    loadUrl(chatUrl)
                }
            },
            update = { view ->
                if (view.url != chatUrl) {
                    view.loadUrl(chatUrl)
                }
            }
        )
    }
}

@Composable
fun ServiceSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    isLoading: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
        }
        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
        } else {
            Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
        }
    }
}

@Composable
fun StatusBadge(online: Boolean, textOn: String, textOff: String) {
    val bgColor = if (online) Color(0xFF1B5E20) else Color(0xFF7F0000)
    Surface(color = bgColor, shape = RoundedCornerShape(8.dp)) {
        Text(
            text = if (online) textOn else textOff,
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun ConfigDialog(
    currentUrl: String,
    currentUser: String,
    allowedTabs: List<String>,
    appVersion: String,
    isCheckingUpdate: Boolean,
    onCheckUpdates: () -> Unit,
    onDismiss: () -> Unit,
    onLogin: (String, String, String, (Boolean, String) -> Unit) -> Unit
) {
    var urlInput by remember { mutableStateOf(currentUrl) }
    var userInput by remember { mutableStateOf(currentUser) }
    var passInput by remember { mutableStateOf("") }
    var statusMsg by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Conexión y Cuenta") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("URL de ArchBase") },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { urlInput = "http://100.x.x.x:5050/" }) { Text("Tailscale") }
                    TextButton(onClick = { urlInput = "http://192.168.1.x:5050/" }) { Text("Wi-Fi Local") }
                }
                OutlinedTextField(
                    value = userInput,
                    onValueChange = { userInput = it },
                    label = { Text("Usuario") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = passInput,
                    onValueChange = { passInput = it },
                    label = { Text("Contraseña") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
                Text(
                    text = "Sesión activa: $currentUser (${allowedTabs.joinToString(", ")})",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray
                )

                HorizontalDivider(color = ArgusBorder)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Versión v$appVersion",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray
                    )
                    OutlinedButton(
                        enabled = !isCheckingUpdate,
                        onClick = onCheckUpdates
                    ) {
                        Text(if (isCheckingUpdate) "Buscando..." else "Buscar actualizaciones", fontSize = 12.sp)
                    }
                }

                if (statusMsg.isNotEmpty()) {
                    Text(
                        text = statusMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isError) MaterialTheme.colorScheme.error else ColorNet
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onLogin(urlInput, userInput, passInput) { ok, msg ->
                    isError = !ok
                    statusMsg = msg
                    if (ok) {
                        passInput = ""
                        onDismiss()
                    }
                }
            }) { Text("Iniciar sesión") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        }
    )
}

// ==========================================
// PANTALLA PRINCIPAL DE INICIO DE SESIÓN
// ==========================================
@Composable
fun LoginScreen(vm: HomelabViewModel) {
    var urlInput by remember { mutableStateOf(vm.baseUrl) }
    var userInput by remember { mutableStateOf("") }
    var passInput by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ArgusBg)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = ArgusCard),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ArgusBorder, RoundedCornerShape(16.dp))
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Olezis • Homelab",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = "Inicia sesión para administrar ArchBase y ARCH-2",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray
                )

                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("Servidor ArchBase") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = urlInput.contains("100."),
                        onClick = { urlInput = "http://100.x.x.x:5050/" },
                        label = { Text("Tailscale") }
                    )
                    FilterChip(
                        selected = urlInput.contains("192.168."),
                        onClick = { urlInput = "http://192.168.1.x:5050/" },
                        label = { Text("Wi-Fi Local") }
                    )
                }

                OutlinedTextField(
                    value = userInput,
                    onValueChange = { userInput = it },
                    label = { Text("Usuario") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = passInput,
                    onValueChange = { passInput = it },
                    label = { Text("Contraseña") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        TextButton(onClick = { showPassword = !showPassword }) {
                            Text(if (showPassword) "Ocultar" else "Ver", fontSize = 11.sp)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMsg.isNotEmpty()) {
                    Text(
                        text = errorMsg,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Button(
                    enabled = !isLoading && userInput.isNotBlank() && passInput.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    onClick = {
                        isLoading = true
                        errorMsg = ""
                        vm.loginWithUser(urlInput.trim(), userInput.trim(), passInput) { ok, msg ->
                            isLoading = false
                            if (ok) {
                                vm.refreshStatus()
                            } else {
                                errorMsg = msg
                            }
                        }
                    }
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Conectando...")
                    } else {
                        Text("Iniciar sesión", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}