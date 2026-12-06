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
import androidx.compose.foundation.BorderStroke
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

data class NavCategory(
    val id: String,
    val code: String,
    val label: String,
    val subTabIds: List<String>
)

data class SubTabItem(
    val id: String,
    val code: String,
    val label: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val vm: HomelabViewModel = viewModel()
            EvaMagiTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = EvaColors.VoidBg
                ) {
                    if (vm.apiKey.isBlank()) {
                        MagiLoginScreen(vm)
                    } else {
                        HomelabScreen(vm)
                    }
                }
            }
        }
    }
}

@Composable
fun HomelabScreen(vm: HomelabViewModel = viewModel()) {
    val allCategories = listOf(
        NavCategory("servidores", "[01]", "NODOS", listOf("monitor", "servicios", "consola", "vnc")),
        NavCategory("chat", "[02]", "COMMS", listOf("chat")),
        NavCategory("media", "[03]", "ARCHIVOS", listOf("kavita"))
    )

    val serverSubTabs = listOf(
        SubTabItem("monitor", "01.A", "TELEMETRÍA"),
        SubTabItem("servicios", "01.B", "SERVICIOS"),
        SubTabItem("consola", "01.C", "TERMINAL"),
        SubTabItem("vnc", "01.D", "VISOR VNC")
    )

    val visibleCategories = remember(vm.allowedTabs) {
        allCategories.filter { cat ->
            cat.subTabIds.any { it in vm.allowedTabs }
        }.ifEmpty { listOf(allCategories.first()) }
    }

    val visibleServerSubTabs = remember(vm.allowedTabs) {
        serverSubTabs.filter { it.id in vm.allowedTabs }.ifEmpty { listOf(serverSubTabs.first()) }
    }

    var selectedCategoryId by remember { mutableStateOf(visibleCategories.first().id) }
    var selectedServerSubTabId by remember { mutableStateOf(visibleServerSubTabs.first().id) }
    var selectedMediaSubTab by remember { mutableStateOf("videos") }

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

    val activeScreenId = when (selectedCategoryId) {
        "servidores" -> selectedServerSubTabId
        "chat" -> "chat"
        "media" -> if (selectedMediaSubTab == "videos") "videos" else "kavita"
        else -> "monitor"
    }

    var showSettingsDialog by remember { mutableStateOf(false) }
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
        containerColor = EvaColors.VoidBg,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(EvaColors.VoidBg)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MagiTopBanner(
                    username = vm.currentUser.ifBlank { "OPERADOR" },
                    baseOnline = vm.status?.archbase?.online == true,
                    torreOnline = vm.status?.arch2?.online == true,
                    hasError = !vm.errorMessage.isNullOrBlank()
                )

                // Barra de acciones rápidas MAGI
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(EvaColors.PanelBg)
                        .border(1.dp, EvaColors.GridBorder)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val sectorTitle = when (selectedCategoryId) {
                        "servidores" -> "SECTOR // NODOS DE CÓMPUTO"
                        "chat" -> "SECTOR // WORKSPACE COMMS"
                        "media" -> if (selectedMediaSubTab == "videos") "SECTOR // ARCHBASE CINEMA" else "SECTOR // BIBLIOTECA KAVITA"
                        else -> "SECTOR // CONTROL"
                    }
                    Text(
                        text = sectorTitle,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = EvaColors.EvaAmber
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = {
                                vm.refreshStatus()
                                if (activeScreenId == "kavita") vm.refreshKavitaFiles()
                            },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Actualizar", tint = EvaColors.EvaCyan, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = { showSettingsDialog = true },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = "Ajustes", tint = EvaColors.EvaAmber, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = { showLogoutDialog = true },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Salir", tint = EvaColors.EvaRed, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Sub-menú horizontal de Servidores estilo botones tácticos NERV
                if (selectedCategoryId == "servidores" && visibleServerSubTabs.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        visibleServerSubTabs.forEach { sub ->
                            val isSelected = sub.id == selectedServerSubTabId
                            Row(
                                modifier = Modifier
                                    .background(if (isSelected) EvaColors.ActiveFill else EvaColors.CardBg)
                                    .border(1.dp, if (isSelected) EvaColors.EvaAmber else EvaColors.GridBorder)
                                    .clickable { selectedServerSubTabId = sub.id }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = sub.code,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = if (isSelected) EvaColors.EvaOrange else EvaColors.TextDim
                                )
                                Text(
                                    text = sub.label,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = if (isSelected) EvaColors.EvaAmber else EvaColors.TextMain
                                )
                            }
                        }
                    }
                }

                // Sub-menú horizontal de Media
                if (selectedCategoryId == "media") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("videos" to "03.A // VIDEOS", "kavita" to "03.B // KAVITA").forEach { (id, label) ->
                            val isSelected = selectedMediaSubTab == id
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(if (isSelected) EvaColors.ActiveFill else EvaColors.CardBg)
                                    .border(1.dp, if (isSelected) EvaColors.EvaAmber else EvaColors.GridBorder)
                                    .clickable { selectedMediaSubTab = id }
                                    .padding(vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = if (isSelected) EvaColors.EvaAmber else EvaColors.TextMain
                                )
                            }
                        }
                    }
                }
            }
        },
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(EvaColors.PanelBg)
                    .border(1.dp, EvaColors.GridBorder)
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                visibleCategories.forEach { cat ->
                    val active = selectedCategoryId == cat.id
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(if (active) EvaColors.ActiveFill else EvaColors.CardBg)
                            .border(1.dp, if (active) EvaColors.EvaAmber else EvaColors.GridBorder)
                            .clickable { selectedCategoryId = cat.id }
                            .padding(vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = cat.code,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = if (active) EvaColors.EvaOrange else EvaColors.TextDim
                        )
                        Text(
                            text = cat.label,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = if (active) EvaColors.EvaAmber else EvaColors.TextMain
                        )
                    }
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
                .padding(horizontal = if (isFullBleedWeb) 0.dp else 10.dp)
        ) {
            vm.errorMessage?.let { err ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (isFullBleedWeb) 10.dp else 0.dp, vertical = 4.dp)
                        .background(Color(0xFF2B0B0B))
                        .border(1.dp, EvaColors.EvaRed)
                        .padding(8.dp)
                ) {
                    Text(
                        text = "ALERTA DEL SISTEMA: $err",
                        color = EvaColors.EvaRed,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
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
            containerColor = EvaColors.CardBg,
            onDismissRequest = { showShutdownDialog = false },
            title = { Text("CONFIRMAR APAGADO // ARCH-2", fontFamily = FontFamily.Monospace, color = EvaColors.EvaRed, fontWeight = FontWeight.Bold) },
            text = { Text("Se guardará el mundo de Minecraft de forma segura antes de cortar energía en BALTHASAR.", fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = EvaColors.TextMain) },
            confirmButton = {
                MagiTacticalButton(
                    text = "APAGAR TORRE",
                    accent = EvaColors.EvaRed,
                    filled = true,
                    onClick = {
                        showShutdownDialog = false
                        vm.toggleService("torre", false)
                    }
                )
            },
            dismissButton = {
                MagiTacticalButton(text = "CANCELAR", accent = EvaColors.TextDim, onClick = { showShutdownDialog = false })
            }
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            containerColor = EvaColors.CardBg,
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("DESCONECTAR OPERADOR", fontFamily = FontFamily.Monospace, color = EvaColors.EvaAmber, fontWeight = FontWeight.Bold) },
            text = { Text("¿Cerrar enlace de ${vm.currentUser} para autenticar otro operador?", fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = EvaColors.TextMain) },
            confirmButton = {
                MagiTacticalButton(
                    text = "DESCONECTAR",
                    accent = EvaColors.EvaRed,
                    filled = true,
                    onClick = {
                        showLogoutDialog = false
                        vm.logout()
                    }
                )
            },
            dismissButton = {
                MagiTacticalButton(text = "CANCELAR", accent = EvaColors.TextDim, onClick = { showLogoutDialog = false })
            }
        )
    }

    // Diálogo TigerVNC
    vm.vncInstructions?.let { instructions ->
        var copiedLabel by remember(instructions) { mutableStateOf<String?>(null) }
        AlertDialog(
            containerColor = EvaColors.CardBg,
            onDismissRequest = { vm.clearVncInstructions() },
            title = { Text("ENLACE TIGERVNC", fontFamily = FontFamily.Monospace, color = EvaColors.EvaAmber, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectionContainer {
                        Text(
                            text = instructions,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = EvaColors.TextMain
                        )
                    }

                    vm.vncSshCommand?.let { sshCmd ->
                        MagiTacticalButton(
                            text = "COPIAR COMANDO SSH",
                            accent = EvaColors.EvaCyan,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                clipboardManager.setText(AnnotatedString(sshCmd))
                                copiedLabel = "COMANDO SSH COPIADO"
                            }
                        )
                    }

                    vm.vncAddress?.let { addr ->
                        MagiTacticalButton(
                            text = "COPIAR DIRECCIÓN ($addr)",
                            accent = EvaColors.EvaAmber,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                clipboardManager.setText(AnnotatedString(addr))
                                copiedLabel = "DIRECCIÓN $addr COPIADA"
                            }
                        )
                    }

                    copiedLabel?.let { label ->
                        Text(
                            text = "✓ $label",
                            color = EvaColors.EvaGreen,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            },
            confirmButton = {
                MagiTacticalButton(text = "LISTO", filled = true, onClick = { vm.clearVncInstructions() })
            }
        )
    }

    // Diálogo actualización GitHub
    vm.availableUpdate?.let { update ->
        val progress = vm.updateDownloadProgress
        val isReadyToInstall = vm.downloadedApkFile != null
        AlertDialog(
            containerColor = EvaColors.CardBg,
            onDismissRequest = { vm.dismissUpdateDialog() },
            title = { Text("ACTUALIZACIÓN v${update.version}", fontFamily = FontFamily.Monospace, color = EvaColors.EvaAmber, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = update.notes.ifBlank { "Nueva versión disponible para Olezis." },
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = EvaColors.TextMain
                    )
                    if (progress != null) {
                        MagiProgressBar(fraction = progress, accent = EvaColors.EvaCyan)
                        Text(
                            text = "DESCARGANDO PAQUETE... ${(progress * 100).toInt()}%",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = EvaColors.EvaCyan
                        )
                    }
                }
            },
            confirmButton = {
                MagiTacticalButton(
                    text = when {
                        progress != null -> "DESCARGANDO..."
                        isReadyToInstall -> "INSTALAR AHORA"
                        else -> "DESCARGAR E INSTALAR"
                    },
                    filled = true,
                    enabled = progress == null,
                    onClick = { vm.downloadAndInstallUpdate(update) }
                )
            },
            dismissButton = {
                if (progress == null) {
                    MagiTacticalButton(text = "MÁS TARDE", accent = EvaColors.TextDim, onClick = { vm.dismissUpdateDialog() })
                }
            }
        )
    }
}

// ==========================================
// PESTAÑA 1: TELEMETRÍA MAGI-01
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
                code = "NODE.01",
                title = "ARCHBASE",
                subtitle = "512 GB • ${base?.cpu_percent ?: 0}% CPU",
                online = base?.online == true,
                selected = selectedHost == 0,
                modifier = Modifier.weight(1f),
                onClick = { selectedHost = 0 }
            )
            HostSelectorCard(
                code = "NODE.02",
                title = "ARCH-2",
                subtitle = if (torre?.online == true) "160 GB • ${torre.cpu_percent}% CPU" else "OFFLINE",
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
                    sysCode = "CPU.01",
                    title = "PROCESADOR CENTRAL",
                    subtitle = if (isTorre) "Núcleo Principal (ARCH-2)" else "AMD A6-4400M APU (ArchBase)",
                    bigValue = "$pct%",
                    points = history.cpu,
                    accent = EvaColors.EvaCyan,
                    stats = listOf(
                        "CARGA" to "$pct%",
                        "FRECUENCIA" to "$ghz GHz",
                        "HILOS" to "$cores",
                        "ESTADO" to if (!isTorre || torre?.online == true) "ACTIVO" else "INACTIVO"
                    )
                )
            }

            item {
                val used = if (isTorre) torre?.ram_used_mb ?: 0 else base?.ram_used_mb ?: 0
                val total = if (isTorre) torre?.ram_total_mb ?: 16384 else base?.ram_total_mb ?: 7399
                val pct = ((used.toFloat() / total.coerceAtLeast(1)) * 100).toInt()
                ArgusChartSectionCard(
                    sysCode = "MEM.02",
                    title = "MEMORIA RAM",
                    subtitle = if (isTorre) "16 GB DDR4 (ARCH-2)" else "7.2 GB DDR3 (ArchBase)",
                    bigValue = "$pct%",
                    points = history.ram,
                    accent = EvaColors.EvaViolet,
                    stats = listOf(
                        "ASIGNADA" to "$used MB (${String.format("%.1f", used / 1024f)} GB)",
                        "DISPONIBLE" to "${(total - used).coerceAtLeast(0)} MB",
                        "CAPACIDAD" to "$total MB",
                        "ÍNDICE" to "$pct%"
                    )
                )
            }

            item {
                val partitions = if (isTorre) torre?.partitions.orEmpty() else base?.partitions.orEmpty()
                ArgusDisksCard(
                    serverLabel = if (isTorre) "ARCH-2 (160 GB + UNIDADES)" else "ARCHBASE (512 GB + UNIDADES)",
                    partitions = partitions
                )
            }

            item {
                val rx = if (isTorre) torre?.net_rx_kbps ?: 0.0 else base?.net_rx_kbps ?: 0.0
                val tx = if (isTorre) torre?.net_tx_kbps ?: 0.0 else base?.net_tx_kbps ?: 0.0
                ArgusChartSectionCard(
                    sysCode = "NET.03",
                    title = "ENLACE DE RED",
                    subtitle = if (isTorre) "Bus Gigabit Interno" else "Interfaz Tailscale0",
                    bigValue = "$rx KB/s",
                    points = history.net,
                    accent = EvaColors.EvaGreen,
                    stats = listOf(
                        "ENTRADA (RX)" to "$rx KB/s",
                        "SALIDA (TX)" to "$tx KB/s",
                        "TÚNEL MC" to if (base?.tunnel_mc == true) "ENLAZADO" else "CERRADO",
                        "TÚNEL IA" to if (base?.tunnel_ia == true) "ENLAZADO" else "CERRADO"
                    )
                )
            }

            if (isTorre) {
                item {
                    val st = torre?.gpu_state ?: "auto"
                    val temp = torre?.gpu_temp_c ?: 0
                    val mod = torre?.modelo_activo?.ifBlank { "NINGUNO EN VRAM" } ?: "NINGUNO EN VRAM"
                    ArgusChartSectionCard(
                        sysCode = "GPU.04",
                        title = "ACELERADOR GRÁFICO",
                        subtitle = "AMD Radeon RX 550 / RX 560",
                        bigValue = if (st == "on") "ACTIVA" else "AUTO",
                        points = history.gpu,
                        accent = EvaColors.EvaOrange,
                        stats = listOf(
                            "BUS PCIE" to st.uppercase(),
                            "TEMPERATURA" to if (temp > 0) "$temp °C" else "SUSPENDIDA",
                            "MOTOR" to "VULKAN (AMDGPU)",
                            "MODELO IA" to mod
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun ArgusChartSectionCard(
    sysCode: String,
    title: String,
    subtitle: String,
    bigValue: String,
    points: List<Float>,
    accent: Color,
    stats: List<Pair<String, String>>
) {
    MagiModule(
        sysCode = sysCode,
        title = title,
        subtitle = subtitle,
        bigVal = bigValue,
        accent = accent
    ) {
        ArgusLineChart(
            points = points,
            accent = accent,
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("-90s", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = EvaColors.TextDim)
            Text("TIEMPO REAL", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = accent)
        }

        Spacer(modifier = Modifier.height(6.dp))
        HorizontalDivider(color = EvaColors.GridBorder)
        Spacer(modifier = Modifier.height(6.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (row in stats.chunked(2)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for ((k, v) in row) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(k, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = EvaColors.TextDim)
                            Text(
                                text = v,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = EvaColors.TextMain,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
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

    MagiModule(
        sysCode = "DSK.05",
        title = "UNIDADES DE ALMACENAMIENTO",
        subtitle = serverLabel,
        bigVal = "${String.format("%.0f", totalSumGb)} GB",
        accent = EvaColors.EvaAmber
    ) {
        if (partitions.isEmpty()) {
            Text(
                text = "SIN PARTICIONES MONTADAS EN ESTE NODO.",
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = EvaColors.TextDim
            )
        } else {
            partitions.forEachIndexed { index, part ->
                if (index > 0) {
                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = EvaColors.GridBorder)
                    Spacer(modifier = Modifier.height(8.dp))
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = part.mountpoint,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = EvaColors.TextMain
                            )
                            Text(
                                text = "${part.device} • ${part.fstype.uppercase()}",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = EvaColors.TextDim
                            )
                        }
                        Text(
                            text = "${part.percent}%",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = EvaColors.EvaAmber
                        )
                    }

                    MagiProgressBar(
                        fraction = (part.percent / 100f).coerceIn(0f, 1f),
                        accent = EvaColors.EvaAmber
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("USADO: ${part.used_gb} GB", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = EvaColors.TextMain)
                        Text("LIBRE: ${part.avail_gb} GB", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = EvaColors.EvaGreen)
                        Text("TOTAL: ${part.total_gb} GB", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = EvaColors.TextDim)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = EvaColors.GridBorder)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "CAPACIDAD COMBINADA: ${String.format("%.1f", usedSumGb)} GB / ${String.format("%.1f", totalSumGb)} GB",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                color = EvaColors.TextDim
            )
        }
    }
}

@Composable
fun HostSelectorCard(
    code: String,
    title: String,
    subtitle: String,
    online: Boolean,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val borderCol = if (selected) EvaColors.EvaAmber else EvaColors.GridBorder
    val bgCol = if (selected) EvaColors.ActiveFill else EvaColors.CardBg
    Column(
        modifier = modifier
            .background(bgCol)
            .border(1.dp, borderCol)
            .magiBrackets(color = if (selected) EvaColors.EvaOrange else EvaColors.GridBorder, bracketLength = 6.dp)
            .clickable { onClick() }
            .padding(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "$code // $title",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = if (selected) EvaColors.EvaAmber else EvaColors.TextMain,
                modifier = Modifier.weight(1f)
            )
            StatusBadge(online = online, textOn = "ON", textOff = "OFF")
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            color = EvaColors.TextDim,
            maxLines = 1
        )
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
            .background(EvaColors.VoidBg)
            .border(1.dp, EvaColors.GridBorder)
    ) {
        val w = size.width
        val h = size.height

        val gridColor = EvaColors.GridBorder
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
            brush = Brush.verticalGradient(listOf(accent.copy(alpha = 0.28f), Color.Transparent))
        )
        drawPath(
            path = linePath,
            color = accent,
            style = Stroke(width = 2.5f)
        )
    }
}

// ==========================================
// PESTAÑA 2: CONTROL DE SERVICIOS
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
            MagiModule(
                sysCode = "SRV.01",
                title = "MELCHIOR // ARCHBASE",
                subtitle = "NODO PUENTE Y ENRUTAMIENTO",
                bigVal = if (base?.online == true) "ONLINE" else "OFFLINE",
                accent = if (base?.online == true) EvaColors.EvaGreen else EvaColors.EvaRed
            ) {
                ServiceSwitchRow(
                    title = "ESCRITORIO ARCHBASE (VNC :5901)",
                    subtitle = "Entorno gráfico ligero XFCE",
                    checked = base?.escritorio_activo == true,
                    isLoading = vm.loadingService == "escritorio_base",
                    enabled = base?.online == true && vm.loadingService == null,
                    onCheckedChange = { vm.toggleService("escritorio_base", it) }
                )
            }
        }

        item {
            val torre = st?.arch2
            val torreOnline = torre?.online == true
            MagiModule(
                sysCode = "SRV.02",
                title = "BALTHASAR // ARCH-2",
                subtitle = "NODO DE CÓMPUTO E INFERENCIA",
                bigVal = if (torreOnline) "ONLINE" else "OFFLINE",
                accent = if (torreOnline) EvaColors.EvaGreen else EvaColors.EvaRed
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ServiceSwitchRow(
                        title = "SERVIDOR MINECRAFT (NEOFORGE)",
                        subtitle = "Puerto 25565 • Guardado seguro al apagar",
                        checked = torre?.minecraft_activo == true,
                        isLoading = vm.loadingService == "minecraft",
                        enabled = torreOnline && vm.loadingService == null,
                        onCheckedChange = { vm.toggleService("minecraft", it) }
                    )

                    HorizontalDivider(color = EvaColors.GridBorder)

                    val modeloText = if (!torre?.modelo_activo.isNullOrBlank()) {
                        "EN VRAM: ${torre?.modelo_activo}"
                    } else {
                        "Ollama + Open WebUI (:8080)"
                    }
                    ServiceSwitchRow(
                        title = "MOTOR IA LOCAL (OLLAMA)",
                        subtitle = modeloText,
                        checked = torre?.ia_activa == true,
                        isLoading = vm.loadingService == "ia",
                        enabled = torreOnline && vm.loadingService == null,
                        onCheckedChange = { vm.toggleService("ia", it) }
                    )

                    HorizontalDivider(color = EvaColors.GridBorder)

                    ServiceSwitchRow(
                        title = "ESCRITORIO TORRE (VNC :5902)",
                        subtitle = "Libera ~400 MB de RAM al apagar",
                        checked = torre?.escritorio_activo == true,
                        isLoading = vm.loadingService == "escritorio_torre",
                        enabled = torreOnline && vm.loadingService == null,
                        onCheckedChange = { vm.toggleService("escritorio_torre", it) }
                    )

                    if (torreOnline) {
                        Spacer(modifier = Modifier.height(4.dp))
                        MagiTacticalButton(
                            text = "■ APAGAR ARCH-2 DE FORMA SEGURA",
                            accent = EvaColors.EvaRed,
                            filled = true,
                            enabled = vm.loadingService == null,
                            onClick = onRequestShutdownTorre,
                            modifier = Modifier.fillMaxWidth()
                        )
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
            MagiTacticalButton(
                text = "ARCHBASE",
                filled = targetHost == "archbase",
                accent = EvaColors.EvaAmber,
                onClick = {
                    targetHost = "archbase"
                    if (username == "archbase") username = vm.currentUser.ifBlank { "usuario" }
                }
            )
            MagiTacticalButton(
                text = "ARCH-2",
                filled = targetHost == "arch2",
                accent = EvaColors.EvaCyan,
                onClick = {
                    targetHost = "arch2"
                    if (username == vm.currentUser || username == "mcuser") username = "archbase"
                }
            )
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text("USUARIO SSH", fontFamily = FontFamily.Monospace, fontSize = 10.sp) },
                singleLine = true,
                shape = RoundedCornerShape(2.dp),
                colors = magiTextFieldColors(),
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
                MagiTacticalButton(
                    text = "▶ CONECTAR",
                    filled = true,
                    accent = EvaColors.EvaGreen,
                    onClick = { vm.connectTerminal(targetHost, username) }
                )
            } else {
                MagiTacticalButton(
                    text = "■ DESCONECTAR",
                    accent = EvaColors.EvaRed,
                    onClick = { vm.disconnectTerminal() }
                )
            }
            MagiTacticalButton(text = "CTRL+C", enabled = vm.isTerminalConnected, accent = EvaColors.EvaOrange, onClick = { vm.sendTerminalRaw("\u0003") })
            MagiTacticalButton(text = "SALIR TMUX", enabled = vm.isTerminalConnected, accent = EvaColors.EvaAmber, onClick = { vm.sendTerminalRaw("\u0002d") })
            MagiTacticalButton(text = "TAB", enabled = vm.isTerminalConnected, accent = EvaColors.EvaCyan, onClick = { vm.sendTerminalRaw("\t") })
            MagiTacticalButton(text = "LIMPIAR", accent = EvaColors.TextDim, onClick = { vm.clearTerminalScreen() })
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF050608))
                .border(1.dp, EvaColors.EvaAmber)
                .magiBrackets(color = EvaColors.EvaOrange, bracketLength = 7.dp)
                .padding(10.dp)
        ) {
            Text(
                text = vm.terminalOutput,
                color = EvaColors.EvaGreen,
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
                placeholder = {
                    Text(
                        text = if (hideInput) "CONTRASEÑA OCULTA..." else "COMANDO (EJ. LS, OLLAMA LIST)...",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(2.dp),
                colors = magiTextFieldColors(),
                visualTransformation = if (hideInput) PasswordVisualTransformation() else VisualTransformation.None,
                trailingIcon = {
                    TextButton(onClick = { hideInput = !hideInput }) {
                        Text(if (hideInput) "VER" else "CLAVE", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = EvaColors.EvaAmber)
                    }
                },
                modifier = Modifier.weight(1f)
            )
            MagiTacticalButton(
                text = "▶",
                filled = true,
                enabled = vm.isTerminalConnected,
                onClick = {
                    vm.sendTerminalRaw(commandInput + "\n")
                    commandInput = ""
                    hideInput = false
                },
                modifier = Modifier.height(52.dp)
            )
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
            MagiTacticalButton(
                text = "ARCHBASE (${vm.currentUser})",
                filled = !isTorre,
                accent = EvaColors.EvaAmber,
                onClick = { selectedHost = "archbase" }
            )
            MagiTacticalButton(
                text = "ARCH-2 (${vm.currentUser})",
                filled = isTorre,
                accent = EvaColors.EvaCyan,
                onClick = { selectedHost = "arch2" }
            )
            Spacer(modifier = Modifier.weight(1f))
            if (isVncActive) {
                MagiTacticalButton(text = "↻ RECARGAR", accent = EvaColors.EvaGreen, onClick = { reloadNonce++ })
            }
        }

        if (!isHostOnline) {
            MagiModule(
                sysCode = "VNC.ERR",
                title = if (isTorre) "ARCH-2 FUERA DE LÍNEA" else "ARCHBASE SIN ENLACE",
                subtitle = "ENLACE DE VIDEO NO DISPONIBLE",
                bigVal = "OFFLINE",
                accent = EvaColors.EvaRed
            ) {
                Text(
                    text = "Enciende el nodo primero para inicializar su servidor gráfico XFCE.",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = EvaColors.TextDim
                )
            }
        } else if (!isVncActive) {
            MagiModule(
                sysCode = "VNC.IDLE",
                title = "ENTORNO GRÁFICO DETENIDO",
                subtitle = if (isTorre) "NODO BALTHASAR (ARCH-2)" else "NODO MELCHIOR (ARCHBASE)",
                bigVal = "STANDBY",
                accent = EvaColors.EvaAmber
            ) {
                Text(
                    text = "El escritorio XFCE está apagado para conservar ~400 MB de RAM.",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = EvaColors.TextDim
                )
                Spacer(modifier = Modifier.height(10.dp))
                MagiTacticalButton(
                    text = if (isToggling) "INICIALIZANDO ENTORNO..." else "▶ ENCENDER ESCRITORIO VIRTUAL",
                    filled = true,
                    enabled = !isToggling,
                    onClick = { vm.toggleService(serviceKey, true) },
                    modifier = Modifier.fillMaxWidth()
                )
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
                    .background(EvaColors.VoidBg)
                    .border(1.dp, EvaColors.EvaAmber)
                    .magiBrackets(color = EvaColors.EvaOrange, bracketLength = 7.dp)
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
// PESTAÑA 5: VIDEOS Y SERIES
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
                setBackgroundColor(android.graphics.Color.parseColor("#07080B"))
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
            placeholder = { Text("FILTRAR ARCHIVO O MANGA EN KAVITA...", fontFamily = FontFamily.Monospace, fontSize = 11.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = EvaColors.EvaAmber) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Limpiar", tint = EvaColors.EvaRed)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(2.dp),
            colors = magiTextFieldColors()
        )

        if (vm.isLoadingFiles) {
            LinearProgressIndicator(
                color = EvaColors.EvaAmber,
                trackColor = EvaColors.VoidBg,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (filtered.isEmpty() && !vm.isLoadingFiles) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("SIN REGISTROS EN EL ARCHIVO KAVITA.", fontFamily = FontFamily.Monospace, color = EvaColors.TextDim)
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(filtered) { file ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(EvaColors.CardBg)
                            .border(1.dp, EvaColors.GridBorder)
                            .magiBrackets(color = EvaColors.EvaAmber, bracketLength = 6.dp)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = file.nombre,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = EvaColors.TextMain,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${file.extension.uppercase()} • ${file.tamano_mb} MB • ${file.biblioteca.uppercase()}",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = EvaColors.TextDim
                            )
                        }
                        MagiTacticalButton(
                            text = "⬇ BAJAR",
                            accent = EvaColors.EvaCyan,
                            onClick = { vm.downloadKavitaFile(file) }
                        )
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
            .background(EvaColors.VoidBg)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(EvaColors.PanelBg)
                .border(1.dp, EvaColors.GridBorder)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MagiHexAvatar(title = vm.currentUser.ifBlank { "OP" }, isOnline = true, size = 28.dp)
                Text(
                    text = "CANAL ENCRIPTADO // ${vm.currentUser.uppercase()}",
                    color = EvaColors.EvaAmber,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            IconButton(
                onClick = { webViewRef?.reload() },
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Recargar chat",
                    tint = EvaColors.EvaCyan,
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
                    setBackgroundColor(android.graphics.Color.parseColor("#07080B"))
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
            Text(title, fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = EvaColors.TextMain)
            Text(subtitle, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = EvaColors.TextDim)
        }
        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = EvaColors.EvaAmber)
        } else {
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = EvaColors.VoidBg,
                    checkedTrackColor = EvaColors.EvaAmber,
                    uncheckedThumbColor = EvaColors.TextDim,
                    uncheckedTrackColor = EvaColors.InputBg,
                    uncheckedBorderColor = EvaColors.GridBorder
                )
            )
        }
    }
}

@Composable
fun StatusBadge(online: Boolean, textOn: String, textOff: String) {
    val accent = if (online) EvaColors.EvaGreen else EvaColors.EvaRed
    Box(
        modifier = Modifier
            .background(EvaColors.VoidBg)
            .border(1.dp, accent)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = if (online) textOn else textOff,
            color = accent,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp
        )
    }
}

@Composable
fun magiTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = EvaColors.EvaAmber,
    unfocusedBorderColor = EvaColors.GridBorder,
    focusedContainerColor = EvaColors.InputBg,
    unfocusedContainerColor = EvaColors.InputBg,
    focusedTextColor = EvaColors.TextMain,
    unfocusedTextColor = EvaColors.TextMain,
    focusedLabelColor = EvaColors.EvaAmber,
    unfocusedLabelColor = EvaColors.TextDim,
    cursorColor = EvaColors.EvaAmber
)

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
        containerColor = EvaColors.CardBg,
        onDismissRequest = onDismiss,
        title = { Text("PARÁMETROS DE ENLACE MAGI", fontFamily = FontFamily.Monospace, color = EvaColors.EvaAmber, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("URL NODO ARCHBASE", fontFamily = FontFamily.Monospace, fontSize = 10.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(2.dp),
                    colors = magiTextFieldColors()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MagiTacticalButton(text = "TAILSCALE", accent = EvaColors.EvaAmber, onClick = { urlInput = "http://100.117.171.48:5050/" }, modifier = Modifier.weight(1f))
                    MagiTacticalButton(text = "WI-FI LOCAL", accent = EvaColors.EvaCyan, onClick = { urlInput = "http://192.168.1.86:5050/" }, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(
                    value = userInput,
                    onValueChange = { userInput = it },
                    label = { Text("OPERADOR", fontFamily = FontFamily.Monospace, fontSize = 10.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(2.dp),
                    colors = magiTextFieldColors()
                )
                OutlinedTextField(
                    value = passInput,
                    onValueChange = { passInput = it },
                    label = { Text("CLAVE DE ACCESO", fontFamily = FontFamily.Monospace, fontSize = 10.sp) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    shape = RoundedCornerShape(2.dp),
                    colors = magiTextFieldColors()
                )
                Text(
                    text = "ACTIVO: ${currentUser.uppercase()} [${allowedTabs.joinToString(", ").uppercase()}]",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = EvaColors.TextDim
                )

                HorizontalDivider(color = EvaColors.GridBorder)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "BUILD v$appVersion",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        color = EvaColors.TextDim
                    )
                    MagiTacticalButton(
                        text = if (isCheckingUpdate) "ESCANEANDO..." else "BUSCAR UPDATE",
                        accent = EvaColors.EvaCyan,
                        enabled = !isCheckingUpdate,
                        onClick = onCheckUpdates
                    )
                }

                if (statusMsg.isNotEmpty()) {
                    Text(
                        text = statusMsg,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = if (isError) EvaColors.EvaRed else EvaColors.EvaGreen
                    )
                }
            }
        },
        confirmButton = {
            MagiTacticalButton(
                text = "SINCRONIZAR",
                filled = true,
                onClick = {
                    onLogin(urlInput, userInput, passInput) { ok, msg ->
                        isError = !ok
                        statusMsg = msg
                        if (ok) {
                            passInput = ""
                            onDismiss()
                        }
                    }
                }
            )
        },
        dismissButton = {
            MagiTacticalButton(text = "CERRAR", accent = EvaColors.TextDim, onClick = onDismiss)
        }
    )
}

// ==========================================
// PANTALLA DE INICIO DE SESIÓN MAGI-01
// ==========================================
@Composable
fun MagiLoginScreen(vm: HomelabViewModel) {
    var urlInput by remember { mutableStateOf(vm.baseUrl) }
    var userInput by remember { mutableStateOf("") }
    var passInput by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EvaColors.VoidBg)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(EvaColors.CardBg)
                .border(1.dp, EvaColors.EvaAmber)
                .magiBrackets(color = EvaColors.EvaOrange, bracketLength = 10.dp)
                .padding(18.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(EvaColors.EvaAmber)
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "NERV // SISTEMA CENTRAL MAGI-01",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = EvaColors.VoidBg
                )
            }

            Column {
                Text(
                    text = "TERMINAL DE CONTROL OLEZIS",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = EvaColors.TextMain
                )
                Text(
                    text = "AUTENTICACIÓN REQUERIDA PARA ENLACE DE NODOS",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = EvaColors.TextDim
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MagiTacticalButton(
                    text = "[ TAILSCALE VPN ]",
                    filled = urlInput.contains("100."),
                    accent = EvaColors.EvaAmber,
                    onClick = { urlInput = "http://100.117.171.48:5050/" },
                    modifier = Modifier.weight(1f)
                )
                MagiTacticalButton(
                    text = "[ RED LOCAL LAN ]",
                    filled = urlInput.contains("192.168."),
                    accent = EvaColors.EvaCyan,
                    onClick = { urlInput = "http://192.168.1.86:5050/" },
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = urlInput,
                onValueChange = { urlInput = it },
                label = { Text("NODO DE ENLACE (ARCHBASE)", fontFamily = FontFamily.Monospace, fontSize = 10.sp) },
                singleLine = true,
                shape = RoundedCornerShape(2.dp),
                colors = magiTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = userInput,
                onValueChange = { userInput = it },
                label = { Text("ID DE OPERADOR", fontFamily = FontFamily.Monospace, fontSize = 10.sp) },
                singleLine = true,
                shape = RoundedCornerShape(2.dp),
                colors = magiTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = passInput,
                onValueChange = { passInput = it },
                label = { Text("CÓDIGO DE ACCESO", fontFamily = FontFamily.Monospace, fontSize = 10.sp) },
                singleLine = true,
                shape = RoundedCornerShape(2.dp),
                colors = magiTextFieldColors(),
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    TextButton(onClick = { showPassword = !showPassword }) {
                        Text(if (showPassword) "OCULTAR" else "VER", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = EvaColors.EvaAmber)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            if (errorMsg.isNotEmpty()) {
                Text(
                    text = "ERROR DE ENLACE: $errorMsg",
                    color = EvaColors.EvaRed,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp
                )
            }

            MagiTacticalButton(
                text = if (isLoading) "SINCRONIZANDO ENLACE..." else "▶ INICIAR SINCRONIZACIÓN",
                filled = true,
                enabled = !isLoading && userInput.isNotBlank() && passInput.isNotBlank(),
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
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
            )
        }
    }
}