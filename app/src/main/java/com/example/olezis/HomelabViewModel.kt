package com.example.olezis

import android.app.Application
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import kotlin.time.Duration.Companion.seconds

data class HostHistory(
    val cpu: List<Float> = List(30) { 0f },
    val ram: List<Float> = List(30) { 0f },
    val disk: List<Float> = List(30) { 0f },
    val net: List<Float> = List(30) { 0f },
    val gpu: List<Float> = List(30) { 0f }
)

data class AppUpdateInfo(
    val version: String,
    val notes: String,
    val apkUrl: String
)

class HomelabViewModel(application: Application) : AndroidViewModel(application) {
    companion object {
        const val GITHUB_REPO = "aralez05/Olezis"
    }

    private val prefs = application.getSharedPreferences("homelab_prefs", Context.MODE_PRIVATE)

    var baseUrl by mutableStateOf(prefs.getString("base_url", "http://100.x.x.x:5050/") ?: "http://100.x.x.x:5050/")
        private set

    var apiKey by mutableStateOf(prefs.getString("api_key", "") ?: "")
        private set

    var status by mutableStateOf<StatusResponse?>(null)
        private set

    var baseHistory by mutableStateOf(HostHistory())
        private set

    var torreHistory by mutableStateOf(HostHistory())
        private set

    var kavitaFiles by mutableStateOf<List<KavitaFile>>(emptyList())
        private set

    var loadingService by mutableStateOf<String?>(null)
        private set

    var isLoadingFiles by mutableStateOf(false)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    var snackbarMessage by mutableStateOf<String?>(null)
        private set

    // Estado de Consola SSH Interactiva
    var terminalOutput by mutableStateOf("Selecciona servidor y usuario (ej. usuario, archbase, mcuser) y pulsa Conectar.\n")
        private set

    var isTerminalConnected by mutableStateOf(false)
        private set

    // Instrucciones y comandos separados de TigerVNC
    var vncInstructions by mutableStateOf<String?>(null)
    var vncSshCommand by mutableStateOf<String?>(null)
    var vncAddress by mutableStateOf<String?>(null)

    // Estado del sistema de actualizaciones desde GitHub
    var availableUpdate by mutableStateOf<AppUpdateInfo?>(null)
        private set
    var isCheckingUpdate by mutableStateOf(false)
        private set
    var updateDownloadProgress by mutableStateOf<Float?>(null)
        private set
    var downloadedApkFile by mutableStateOf<File?>(null)
        private set

    var currentUser by mutableStateOf(prefs.getString("username", "admin") ?: "admin")
        private set

    var allowedTabs by mutableStateOf(
        prefs.getString("allowed_tabs", "monitor,servicios,consola,vnc,kavita")
            ?.split(",")
            ?.filter { it.isNotBlank() }
            ?: listOf("monitor", "servicios")
    )
        private set

    val isAdminUser: Boolean
        get() = currentUser.trim().equals("yuriel", ignoreCase = true)

    // --- ESTADO DE IA CHAT (1x) ---
    var iaModelsData by mutableStateOf(IaModelsResponse())
        private set
    var isLoadingIaModels by mutableStateOf(false)
        private set
    var selectedChatModel by mutableStateOf("")
        private set
    var chatReasoningMode by mutableStateOf("razonar")
        private set
    var iaChatsList by mutableStateOf<List<IaChatSummary>>(emptyList())
        private set
    var activeIaChat by mutableStateOf<IaChatSession?>(null)
        private set
    var isSendingIaChat by mutableStateOf(false)
        private set
    var isPreloadingModel by mutableStateOf(false)
        private set

    // --- ESTADO DE SISTEMA MAGI (3x IA + SESIONES) ---
    var melchiorModel by mutableStateOf("")
        private set
    var balthasarModel by mutableStateOf("")
        private set
    var casperModel by mutableStateOf("")
        private set
    var magiThinkingLevel by mutableStateOf("bajo")
        private set
    var magiDiscussionRounds by mutableIntStateOf(1)
        private set
    var magiReasoningMode by mutableStateOf("razonar")
        private set
    var magiResourceCheck by mutableStateOf<MagiCheckResponse?>(null)
        private set
    var isCheckingMagi by mutableStateOf(false)
        private set
    var isDeliberatingMagi by mutableStateOf(false)
        private set
    var magiResult by mutableStateOf<MagiDeliberateResponse?>(null)
        private set

    var magiSessionsList by mutableStateOf<List<MagiSessionSummary>>(emptyList())
        private set
    var activeMagiSessionId by mutableStateOf<String?>(null)
        private set
    var activeMagiSessionTitle by mutableStateOf("")
        private set
    var magiPreviousTurns by mutableStateOf<List<MagiTurnRecord>>(emptyList())
        private set
    var isLoadingMagiSessions by mutableStateOf(false)
        private set

    private var activeWebSocket: WebSocket? = null

    init {
        enforceUserRoleLimits()
        checkForUpdates(silent = true)

        viewModelScope.launch {
            while (isActive) {
                if (apiKey.isNotBlank()) {
                    refreshStatus(silent = true)
                }
                delay(3.seconds)
            }
        }
    }

    /** Aplica los mismos límites de rol que el cliente desktop (yuriel = sin restricciones) */
    fun enforceUserRoleLimits() {
        if (isAdminUser) return
        if (magiThinkingLevel != "bajo" && magiThinkingLevel != "normal") {
            magiThinkingLevel = "normal"
        }
        val maxR = if (magiThinkingLevel == "bajo") 5 else 2
        if (magiDiscussionRounds > maxR) {
            magiDiscussionRounds = maxR
        }
        if (magiReasoningMode != "rapido" && magiReasoningMode != "razonar") {
            magiReasoningMode = "razonar"
        }
        if (chatReasoningMode != "rapido" && chatReasoningMode != "razonar") {
            chatReasoningMode = "razonar"
        }
    }

    private fun appendPoint(list: List<Float>, value: Float): List<Float> {
        return (list.drop(1) + value.coerceIn(0f, 100f))
    }

    fun saveConfig(newUrl: String, newKey: String) {
        val formattedUrl = newUrl.trim().let { if (it.endsWith("/")) it else "$it/" }
        val cleanKey = newKey.trim()
        baseUrl = formattedUrl
        apiKey = cleanKey
        prefs.edit()
            .putString("base_url", formattedUrl)
            .putString("api_key", cleanKey)
            .apply()
        refreshStatus()
        refreshKavitaFiles()
        refreshIaCatalogAndChats()
    }

    fun refreshStatus(silent: Boolean = false) {
        if (apiKey.isBlank()) {
            if (!silent) {
                errorMessage = "Configura tu API Key en el icono de ajustes arriba a la derecha."
            }
            return
        }
        viewModelScope.launch {
            try {
                val service = ApiClient.getService(baseUrl)

                try {
                    val me = service.getMe(apiKey)
                    currentUser = me.username
                    allowedTabs = me.tabs
                    enforceUserRoleLimits()
                    prefs.edit()
                        .putString("username", me.username)
                        .putString("allowed_tabs", me.tabs.joinToString(","))
                        .apply()
                } catch (_: Exception) { }

                val res = service.getStatus(apiKey)
                status = res
                errorMessage = null

                val b = res.archbase
                val bRamPct = (b.ram_used_mb.toFloat() / b.ram_total_mb.coerceAtLeast(1)) * 100f
                val bNetPct = ((b.net_rx_kbps + b.net_tx_kbps).toFloat() / 50f).coerceIn(0f, 100f)
                baseHistory = baseHistory.copy(
                    cpu = appendPoint(baseHistory.cpu, b.cpu_percent.toFloat()),
                    ram = appendPoint(baseHistory.ram, bRamPct),
                    net = appendPoint(baseHistory.net, bNetPct)
                )

                val t = res.arch2
                if (t.online) {
                    val tRamPct = (t.ram_used_mb.toFloat() / t.ram_total_mb.coerceAtLeast(1)) * 100f
                    val tNetPct = ((t.net_rx_kbps + t.net_tx_kbps).toFloat() / 50f).coerceIn(0f, 100f)
                    val tGpuPct = if (t.gpu_state == "on") (if (t.ia_activa) 85f else 25f) else 0f
                    torreHistory = torreHistory.copy(
                        cpu = appendPoint(torreHistory.cpu, t.cpu_percent.toFloat()),
                        ram = appendPoint(torreHistory.ram, tRamPct),
                        net = appendPoint(torreHistory.net, tNetPct),
                        gpu = appendPoint(torreHistory.gpu, tGpuPct)
                    )
                }
            } catch (e: Exception) {
                if (!silent || status == null) {
                    errorMessage = "Sin conexión con ArchBase (${e.localizedMessage ?: "revisa Tailscale"})"
                }
            }
        }
    }

    fun toggleService(servicio: String, encender: Boolean) {
        if (apiKey.isBlank() || loadingService != null) return
        val accion = if (encender) "on" else "off"
        loadingService = servicio
        viewModelScope.launch {
            try {
                val res = ApiClient.getService(baseUrl).controlService(apiKey, servicio, accion)
                val msg = (res.message ?: res.mensaje).orEmpty()
                snackbarMessage = msg.ifBlank { "Comando ejecutado" }

                val esEscritorio = servicio == "escritorio_base" || servicio == "escritorio_torre"
                if (esEscritorio && accion == "on" && msg.isNotBlank()) {
                    vncInstructions = msg
                    vncSshCommand = res.vnc_info?.ssh_command?.takeIf { it.isNotBlank() }
                        ?: msg.lines().firstOrNull { it.trim().startsWith("ssh ") }?.trim()
                    vncAddress = res.vnc_info?.tigervnc_address?.takeIf { it.isNotBlank() }
                        ?: msg.lines().firstOrNull { it.trim().startsWith("localhost:") }?.trim()
                } else if (esEscritorio && accion == "off") {
                    clearVncInstructions()
                }

                refreshStatus()
                if (servicio == "ia" || servicio == "minecraft" || servicio == "torre") {
                    refreshIaCatalogAndChats()
                }
            } catch (e: Exception) {
                snackbarMessage = "Error al controlar $servicio: ${e.localizedMessage}"
            } finally {
                loadingService = null
            }
        }
    }

    fun clearVncInstructions() {
        vncInstructions = null
        vncSshCommand = null
        vncAddress = null
    }

    // --- CATÁLOGO DE MODELOS IA, CHAT CON HISTORIAL Y SISTEMA MAGI ---
    fun refreshIaCatalogAndChats() {
        if (apiKey.isBlank()) return
        enforceUserRoleLimits()
        isLoadingIaModels = true
        viewModelScope.launch {
            try {
                val api = ApiClient.getService(baseUrl)
                val modelsRes = api.getIaModels(apiKey)
                iaModelsData = modelsRes

                val defaultModel = modelsRes.modelos.firstOrNull { it.activo_en_vram }?.nombre
                    ?: modelsRes.modelos.firstOrNull { it.factible }?.nombre
                    ?: modelsRes.modelos.firstOrNull()?.nombre
                    ?: ""

                if (selectedChatModel.isBlank() && defaultModel.isNotBlank()) {
                    selectedChatModel = defaultModel
                }
                if (melchiorModel.isBlank() && defaultModel.isNotBlank()) {
                    melchiorModel = defaultModel
                    balthasarModel = defaultModel
                    casperModel = defaultModel
                }

                try {
                    iaChatsList = api.getIaChats(apiKey).chats
                } catch (_: Exception) { }

                try {
                    magiSessionsList = api.getMagiSessions(apiKey).sessions
                } catch (_: Exception) { }

                if (melchiorModel.isNotBlank()) {
                    verifyMagiFeasibility()
                }
            } catch (e: Exception) {
                snackbarMessage = "Error sincronizando catálogo IA: ${e.localizedMessage}"
            } finally {
                isLoadingIaModels = false
            }
        }
    }

    fun selectChatModel(modelName: String) {
        selectedChatModel = modelName
    }
    @JvmName("updateChatReasoningMode")
    fun setChatReasoningMode(mode: String) {
        chatReasoningMode = if (!isAdminUser && mode == "profundo") "razonar" else mode
    }

    fun preloadModelInVram(modelName: String) {
        if (apiKey.isBlank() || modelName.isBlank() || isPreloadingModel) return
        isPreloadingModel = true
        viewModelScope.launch {
            try {
                val res = ApiClient.getService(baseUrl).loadIaModel(apiKey, IaLoadRequest(modelName))
                snackbarMessage = res.mensaje
                refreshIaCatalogAndChats()
            } catch (e: Exception) {
                snackbarMessage = "Error cargando en VRAM: ${e.localizedMessage}"
            } finally {
                isPreloadingModel = false
            }
        }
    }

    fun unloadModelFromVram(modelName: String) {
        if (apiKey.isBlank() || modelName.isBlank() || isPreloadingModel) return
        isPreloadingModel = true
        viewModelScope.launch {
            try {
                val res = ApiClient.getService(baseUrl).unloadIaModel(apiKey, IaLoadRequest(modelName))
                snackbarMessage = res.mensaje.ifBlank { "VRAM liberada" }
                refreshIaCatalogAndChats()
            } catch (e: Exception) {
                snackbarMessage = "Error descargando de VRAM: ${e.localizedMessage}"
            } finally {
                isPreloadingModel = false
            }
        }
    }

    fun startNewIaChat() {
        activeIaChat = null
    }

    fun openIaChat(chatId: String) {
        if (apiKey.isBlank()) return
        viewModelScope.launch {
            try {
                val session = ApiClient.getService(baseUrl).getIaChatDetail(apiKey, chatId)
                activeIaChat = session
                if (session.model.isNotBlank()) {
                    selectedChatModel = session.model
                }
            } catch (e: Exception) {
                snackbarMessage = "No se pudo abrir el chat: ${e.localizedMessage}"
            }
        }
    }

    fun deleteIaChat(chatId: String) {
        if (apiKey.isBlank()) return
        viewModelScope.launch {
            try {
                val api = ApiClient.getService(baseUrl)
                api.deleteIaChat(apiKey, chatId)
                if (activeIaChat?.id == chatId) {
                    activeIaChat = null
                }
                iaChatsList = api.getIaChats(apiKey).chats
            } catch (e: Exception) {
                snackbarMessage = "Error eliminando chat: ${e.localizedMessage}"
            }
        }
    }

    fun sendIaPrompt(prompt: String) {
        if (apiKey.isBlank() || prompt.isBlank() || selectedChatModel.isBlank() || isSendingIaChat) return
        isSendingIaChat = true
        viewModelScope.launch {
            try {
                val api = ApiClient.getService(baseUrl)
                val updated = api.sendIaChat(
                    apiKey,
                    IaChatSendRequest(
                        chat_id = activeIaChat?.id,
                        model = selectedChatModel,
                        message = prompt.trim(),
                        reasoning_mode = chatReasoningMode
                    )
                )
                activeIaChat = updated
                iaChatsList = api.getIaChats(apiKey).chats
                refreshIaCatalogAndChats()
            } catch (e: Exception) {
                snackbarMessage = "Error de respuesta IA: ${e.localizedMessage}"
            } finally {
                isSendingIaChat = false
            }
        }
    }

    // --- CONTROLES Y SESIONES DEL SISTEMA MAGI (3x IA) ---
    fun setMagiNodeModel(node: String, model: String) {
        when (node) {
            "melchior" -> melchiorModel = model
            "balthasar" -> balthasarModel = model
            "casper" -> casperModel = model
            "all" -> {
                melchiorModel = model
                balthasarModel = model
                casperModel = model
            }
        }
        verifyMagiFeasibility()
    }

    fun setMagiEffortAndRounds(level: String, rounds: Int) {
        val cleanLvl = level.lowercase()
        magiThinkingLevel = if (!isAdminUser && cleanLvl != "bajo" && cleanLvl != "normal") "normal" else cleanLvl
        val maxAllowed = if (isAdminUser) 10 else if (magiThinkingLevel == "bajo") 5 else 2
        magiDiscussionRounds = rounds.coerceIn(1, maxAllowed)
    }

    @JvmName("updateMagiReasoningMode")
    fun setMagiReasoningMode(mode: String) {
        magiReasoningMode = if (!isAdminUser && mode == "profundo") "razonar" else mode
    }

    fun startNewMagiSession() {
        activeMagiSessionId = null
        activeMagiSessionTitle = ""
        magiPreviousTurns = emptyList()
        magiResult = null
    }

    fun refreshMagiSessions() {
        if (apiKey.isBlank() || isLoadingMagiSessions) return
        isLoadingMagiSessions = true
        viewModelScope.launch {
            try {
                magiSessionsList = ApiClient.getService(baseUrl).getMagiSessions(apiKey).sessions
            } catch (e: Exception) {
                snackbarMessage = "Error cargando sesiones MAGI: ${e.localizedMessage}"
            } finally {
                isLoadingMagiSessions = false
            }
        }
    }

    fun openMagiSession(sessionId: String) {
        if (apiKey.isBlank()) return
        isLoadingMagiSessions = true
        viewModelScope.launch {
            try {
                val detail = ApiClient.getService(baseUrl).getMagiSessionDetail(apiKey, sessionId)
                activeMagiSessionId = detail.id
                activeMagiSessionTitle = detail.title
                magiPreviousTurns = detail.turns
                if (detail.melchior_model.isNotBlank()) melchiorModel = detail.melchior_model
                if (detail.balthasar_model.isNotBlank()) balthasarModel = detail.balthasar_model
                if (detail.casper_model.isNotBlank()) casperModel = detail.casper_model

                detail.turns.lastOrNull()?.let { last ->
                    magiResult = MagiDeliberateResponse(
                        question = last.question,
                        thinking_level = last.thinking_level,
                        discussion_rounds = last.discussion_rounds,
                        rounds_log = last.rounds_log,
                        melchior = last.melchior,
                        balthasar = last.balthasar,
                        casper = last.casper,
                        resolution = last.resolution,
                        session_id = detail.id,
                        session_title = detail.title,
                        turn_number = last.turn_number,
                        turns = detail.turns
                    )
                }
                verifyMagiFeasibility()
            } catch (e: Exception) {
                snackbarMessage = "No se pudo abrir la sesión MAGI: ${e.localizedMessage}"
            } finally {
                isLoadingMagiSessions = false
            }
        }
    }

    fun deleteMagiSession(sessionId: String) {
        if (apiKey.isBlank()) return
        viewModelScope.launch {
            try {
                ApiClient.getService(baseUrl).deleteMagiSession(apiKey, sessionId)
                magiSessionsList = magiSessionsList.filterNot { it.id == sessionId }
                if (activeMagiSessionId == sessionId) {
                    startNewMagiSession()
                }
                snackbarMessage = "Sesión MAGI eliminada"
            } catch (e: Exception) {
                snackbarMessage = "Error eliminando sesión MAGI: ${e.localizedMessage}"
            }
        }
    }

    fun verifyMagiFeasibility() {
        if (apiKey.isBlank() || melchiorModel.isBlank() || balthasarModel.isBlank() || casperModel.isBlank()) return
        isCheckingMagi = true
        viewModelScope.launch {
            try {
                magiResourceCheck = ApiClient.getService(baseUrl).checkMagiResources(
                    apiKey,
                    MagiCheckRequest(melchiorModel, balthasarModel, casperModel)
                )
            } catch (e: Exception) {
                magiResourceCheck = MagiCheckResponse(
                    viable = false,
                    titulo_estado = "ERROR DE VERIFICACIÓN",
                    detalle_recursos = e.localizedMessage ?: "Sin respuesta de ArchBase"
                )
            } finally {
                isCheckingMagi = false
            }
        }
    }

    fun executeMagiDeliberation(question: String) {
        if (apiKey.isBlank() || question.isBlank() || isDeliberatingMagi) return
        enforceUserRoleLimits()
        isDeliberatingMagi = true
        viewModelScope.launch {
            try {
                val api = ApiClient.getService(baseUrl)
                val check = api.checkMagiResources(
                    apiKey,
                    MagiCheckRequest(melchiorModel, balthasarModel, casperModel)
                )
                magiResourceCheck = check
                if (!check.viable) {
                    snackbarMessage = check.titulo_estado
                    return@launch
                }
                val res = api.deliberateMagi(
                    apiKey,
                    MagiDeliberateRequest(
                        question = question.trim(),
                        melchior_model = melchiorModel,
                        balthasar_model = balthasarModel,
                        casper_model = casperModel,
                        thinking_level = magiThinkingLevel,
                        discussion_rounds = magiDiscussionRounds,
                        reasoning_mode = magiReasoningMode,
                        session_id = activeMagiSessionId
                    )
                )
                magiResult = res
                if (res.session_id.isNotBlank()) {
                    activeMagiSessionId = res.session_id
                    if (res.session_title.isNotBlank()) {
                        activeMagiSessionTitle = res.session_title
                    }
                    if (res.turns.isNotEmpty()) {
                        magiPreviousTurns = res.turns
                    }
                }
                refreshIaCatalogAndChats()
            } catch (e: Exception) {
                snackbarMessage = "Fallo en deliberación MAGI: ${e.localizedMessage}"
            } finally {
                isDeliberatingMagi = false
            }
        }
    }

    // --- SISTEMA DE ACTUALIZACIONES DESDE GITHUB RELEASES ---
    fun getCurrentAppVersion(): String {
        return try {
            val ctx = getApplication<Application>()
            val pInfo = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
            pInfo.versionName ?: "1.0"
        } catch (_: Exception) {
            "1.0"
        }
    }

    fun checkForUpdates(silent: Boolean = false) {
        if (isCheckingUpdate || GITHUB_REPO.startsWith("TU_USUARIO")) {
            if (!silent && GITHUB_REPO.startsWith("TU_USUARIO")) {
                snackbarMessage = "Configura GITHUB_REPO en HomelabViewModel.kt"
            }
            return
        }
        isCheckingUpdate = true
        viewModelScope.launch {
            try {
                val update = withContext(Dispatchers.IO) {
                    val req = Request.Builder()
                        .url("https://api.github.com/repos/$GITHUB_REPO/releases/latest")
                        .header("Accept", "application/vnd.github+json")
                        .build()

                    ApiClient.sharedOkHttp.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@withContext null
                        val bodyStr = resp.body()?.string() ?: return@withContext null
                        val json = JSONObject(bodyStr)

                        val tagName = json.optString("tag_name", "").removePrefix("v").trim()
                        val notes = json.optString("body", "Mejoras y correcciones generales.")
                        val assets = json.optJSONArray("assets")

                        var apkDownloadUrl = ""
                        if (assets != null) {
                            for (i in 0 until assets.length()) {
                                val asset = assets.getJSONObject(i)
                                val name = asset.optString("name", "")
                                if (name.endsWith(".apk", ignoreCase = true)) {
                                    apkDownloadUrl = asset.optString("browser_download_url", "")
                                    break
                                }
                            }
                        }

                        if (tagName.isNotBlank() && apkDownloadUrl.isNotBlank() && isNewerVersion(tagName, getCurrentAppVersion())) {
                            AppUpdateInfo(version = tagName, notes = notes, apkUrl = apkDownloadUrl)
                        } else {
                            null
                        }
                    }
                }

                if (update != null) {
                    downloadedApkFile = null
                    availableUpdate = update
                } else if (!silent) {
                    snackbarMessage = "Ya tienes la última versión (v${getCurrentAppVersion()})"
                }
            } catch (e: Exception) {
                if (!silent) {
                    snackbarMessage = "No se pudo comprobar actualizaciones: ${e.localizedMessage}"
                }
            } finally {
                isCheckingUpdate = false
            }
        }
    }

    fun downloadAndInstallUpdate(update: AppUpdateInfo) {
        downloadedApkFile?.takeIf { it.exists() }?.let { existingFile ->
            installApk(existingFile)
            return
        }

        if (updateDownloadProgress != null) return
        updateDownloadProgress = 0f

        viewModelScope.launch {
            try {
                val apkFile = withContext(Dispatchers.IO) {
                    val ctx = getApplication<Application>()
                    val dir = ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: ctx.cacheDir
                    val destFile = File(dir, "olezis-v${update.version}.apk")
                    if (destFile.exists()) destFile.delete()

                    val req = Request.Builder().url(update.apkUrl).build()
                    ApiClient.sharedOkHttp.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) throw Exception("Error HTTP ${resp.code()}")
                        val body = resp.body() ?: throw Exception("Archivo vacío")
                        val totalBytes = body.contentLength()

                        body.byteStream().use { input ->
                            FileOutputStream(destFile).use { output ->
                                val buffer = ByteArray(8192)
                                var bytesRead: Int
                                var downloadedBytes = 0L
                                while (input.read(buffer).also { bytesRead = it } != -1) {
                                    output.write(buffer, 0, bytesRead)
                                    downloadedBytes += bytesRead
                                    if (totalBytes > 0) {
                                        val progress = (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f)
                                        withContext(Dispatchers.Main) {
                                            updateDownloadProgress = progress
                                        }
                                    }
                                }
                            }
                        }
                    }
                    destFile
                }

                updateDownloadProgress = null
                downloadedApkFile = apkFile
                installApk(apkFile)
            } catch (e: Exception) {
                updateDownloadProgress = null
                snackbarMessage = "Error descargando actualización: ${e.localizedMessage}"
            }
        }
    }

    private fun installApk(file: File) {
        val ctx = getApplication<Application>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !ctx.packageManager.canRequestPackageInstalls()) {
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${ctx.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(intent)
            snackbarMessage = "Activa 'Permitir desde esta fuente' y vuelve a pulsar Instalar."
            return
        }

        val apkUri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(installIntent)
    }

    fun dismissUpdateDialog() {
        if (updateDownloadProgress == null) {
            availableUpdate = null
        }
    }

    private fun isNewerVersion(remote: String, current: String): Boolean {
        val rParts = remote.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val cParts = current.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }

    // --- CONSOLA SSH WEBSOCKET ---
    fun connectTerminal(host: String, user: String) {
        if (apiKey.isBlank()) {
            snackbarMessage = "Configura tu API Key primero."
            return
        }
        disconnectTerminal(silent = true)
        val cleanUser = user.trim().ifBlank { if (host == "arch2") "archbase" else currentUser.ifBlank { "usuario" } }
        val wsBase = baseUrl.trimEnd('/')
            .replaceFirst("http://", "ws://")
            .replaceFirst("https://", "wss://")
        val wsUrl = "$wsBase/ws/terminal?key=${Uri.encode(apiKey)}&host=$host&user=${Uri.encode(cleanUser)}"

        terminalOutput = "Conectando a $cleanUser@$host...\n"
        val request = Request.Builder().url(wsUrl).build()

        activeWebSocket = ApiClient.sharedOkHttp.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                isTerminalConnected = true
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val cleaned = cleanAnsi(text)
                if (cleaned.isNotEmpty()) {
                    val combined = terminalOutput + cleaned
                    terminalOutput = if (combined.length > 14000) combined.takeLast(14000) else combined
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                isTerminalConnected = false
                terminalOutput += "\n[Sesión cerrada]\n"
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                isTerminalConnected = false
                terminalOutput += "\n[Error de conexión: ${t.localizedMessage}]\n"
            }
        })
    }

    fun sendTerminalRaw(data: String) {
        activeWebSocket?.send(data)
    }

    fun disconnectTerminal(silent: Boolean = false) {
        activeWebSocket?.close(1000, "Cerrado por usuario")
        activeWebSocket = null
        isTerminalConnected = false
        if (!silent) {
            terminalOutput += "\n[Desconectado]\n"
        }
    }

    fun clearTerminalScreen() {
        terminalOutput = ""
    }

    private fun cleanAnsi(input: String): String {
        return input
            .replace(Regex("\u001B\\[[0-9;?]*[ -/]*[@-~]"), "")
            .replace(Regex("\u001B\\][^\u0007]*\u0007"), "")
            .replace("\r\n", "\n")
            .replace("\r", "")
    }

    // --- KAVITA ---
    fun refreshKavitaFiles() {
        if (apiKey.isBlank()) return
        isLoadingFiles = true
        viewModelScope.launch {
            try {
                val res = ApiClient.getService(baseUrl).getKavitaFiles(apiKey)
                kavitaFiles = res.archivos
            } catch (e: Exception) {
                snackbarMessage = "Error cargando Kavita: ${e.localizedMessage}"
            } finally {
                isLoadingFiles = false
            }
        }
    }

    fun downloadKavitaFile(file: KavitaFile) {
        try {
            val cleanBase = baseUrl.trimEnd('/')
            val encodedPath = Uri.encode(file.ruta_completa)
            val downloadUrl = "$cleanBase/kavita/download?path=$encodedPath"

            val request = DownloadManager.Request(Uri.parse(downloadUrl))
                .addRequestHeader("X-API-Key", apiKey)
                .setTitle(file.archivo)
                .setDescription("Descargando desde Kavita (ArchBase)")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, file.archivo)

            val dm = getApplication<Application>().getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            dm.enqueue(request)
            snackbarMessage = "Descargando ${file.archivo} en Descargas..."
        } catch (e: Exception) {
            snackbarMessage = "No se pudo iniciar la descarga: ${e.localizedMessage}"
        }
    }

    fun clearSnackbar() {
        snackbarMessage = null
    }

    fun loginWithUser(newBaseUrl: String, username: String, password: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            try {
                val cleanUrl = if (newBaseUrl.endsWith("/")) newBaseUrl else "$newBaseUrl/"
                baseUrl = cleanUrl

                val res = ApiClient.getService(cleanUrl).login(LoginRequest(username.trim(), password))
                currentUser = res.username
                allowedTabs = res.tabs
                enforceUserRoleLimits()

                val newKey = res.api_key ?: apiKey
                apiKey = newKey

                prefs.edit()
                    .putString("base_url", cleanUrl)
                    .putString("api_key", newKey)
                    .putString("username", res.username)
                    .putString("allowed_tabs", res.tabs.joinToString(","))
                    .apply()

                refreshStatus()
                refreshIaCatalogAndChats()
                onResult(true, "Sesión iniciada como ${res.username}")
            } catch (e: Exception) {
                onResult(false, "Usuario o contraseña incorrectos")
            }
        }
    }

    fun logout() {
        disconnectTerminal()
        apiKey = ""
        currentUser = ""
        allowedTabs = emptyList()
        status = null
        errorMessage = null
        selectedChatModel = ""
        activeIaChat = null
        iaChatsList = emptyList()
        melchiorModel = ""
        balthasarModel = ""
        casperModel = ""
        magiResult = null
        magiResourceCheck = null
        magiSessionsList = emptyList()
        activeMagiSessionId = null
        activeMagiSessionTitle = ""
        magiPreviousTurns = emptyList()
        clearVncInstructions()

        prefs.edit()
            .remove("api_key")
            .remove("username")
            .remove("current_user")
            .remove("allowed_tabs")
            .apply()
    }

    override fun onCleared() {
        super.onCleared()
        disconnectTerminal(silent = true)
    }
}