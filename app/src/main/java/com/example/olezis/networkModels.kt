package com.example.olezis

import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

data class StatusResponse(
    val archbase: ArchBaseStatus,
    val arch2: Arch2Status
)

data class DiskPartition(
    val device: String = "",
    val fstype: String = "",
    val mountpoint: String = "/",
    val total_gb: Double = 0.0,
    val used_gb: Double = 0.0,
    val avail_gb: Double = 0.0,
    val percent: Int = 0
)

data class ArchBaseStatus(
    val online: Boolean = false,
    val cpu_percent: Int = 0,
    val cpu_ghz: Double = 0.0,
    val cpu_cores: Int = 2,
    val ram_used_mb: Int = 0,
    val ram_total_mb: Int = 1,
    val partitions: List<DiskPartition> = emptyList(),
    val net_rx_kbps: Double = 0.0,
    val net_tx_kbps: Double = 0.0,
    val escritorio_activo: Boolean = false,
    val kavita_activo: Boolean = false,
    val tunnel_mc: Boolean = false,
    val tunnel_ia: Boolean = false
)

data class Arch2Status(
    val online: Boolean = false,
    val cpu_percent: Int = 0,
    val cpu_ghz: Double = 0.0,
    val cpu_cores: Int = 4,
    val ram_used_mb: Int = 0,
    val ram_total_mb: Int = 16384,
    val partitions: List<DiskPartition> = emptyList(),
    val net_rx_kbps: Double = 0.0,
    val net_tx_kbps: Double = 0.0,
    val gpu_state: String = "offline",
    val gpu_temp_c: Int = 0,
    val modelo_activo: String = "",
    val minecraft_activo: Boolean = false,
    val ia_activa: Boolean = false,
    val escritorio_activo: Boolean = false
)

data class VncInfo(
    val host: String? = null,
    val display: Int? = null,
    val ssh_command: String? = null,
    val tigervnc_address: String? = null
)

data class ControlResponse(
    val ok: Boolean = false,
    val mensaje: String? = null,
    val message: String? = null,
    val vnc_info: VncInfo? = null
)

data class KavitaFilesResponse(
    val carpetas_monitoreadas: List<String> = emptyList(),
    val total: Int = 0,
    val archivos: List<KavitaFile> = emptyList()
)

data class KavitaFile(
    val nombre: String,
    val archivo: String,
    val extension: String,
    val biblioteca: String,
    val carpeta: String,
    val tamano_mb: Double,
    val fecha: String,
    val ruta_completa: String
)

data class LoginRequest(val username: String, val password: String)

data class UserProfileResponse(
    val username: String,
    val api_key: String? = null,
    val tabs: List<String>
)

// --- MODELOS DE IA CHAT & SISTEMA MAGI (3x IA + SESIONES PERSISTENTES) ---

data class EvaluatedModel(
    val nombre: String = "",
    val size_gb: Double = 0.0,
    val params: String = "",
    val quant: String = "",
    val factible: Boolean = false,
    val estado: String = "",
    val etiqueta: String = "",
    val detalle: String = "",
    val activo_en_vram: Boolean = false,
    val gpu_percent_real: Int = 0
)

data class IaModelsResponse(
    val ram_libre_gb: Double = 0.0,
    val mc_activo: Boolean = false,
    val modelos: List<EvaluatedModel> = emptyList()
)

data class IaLoadRequest(val model: String)

data class IaLoadResponse(
    val ok: Boolean = false,
    val mensaje: String = ""
)

data class IaChatSummary(
    val id: String = "",
    val title: String = "",
    val model: String = "",
    val updated_at: String = "",
    val message_count: Int = 0
)

data class IaChatsListResponse(
    val chats: List<IaChatSummary> = emptyList()
)

data class IaChatMessage(
    val role: String = "",
    val content: String = "",
    val model: String = "",
    val timestamp: String = "",
    val metrics: String = ""
)

data class IaChatSession(
    val id: String = "",
    val title: String = "",
    val model: String = "",
    val updated_at: String = "",
    val messages: List<IaChatMessage> = emptyList()
)

data class IaChatSendRequest(
    val chat_id: String?,
    val model: String,
    val message: String,
    val reasoning_mode: String = "razonar"
)

data class MagiCheckRequest(
    val melchior_model: String,
    val balthasar_model: String,
    val casper_model: String
)

data class MagiCheckResponse(
    val viable: Boolean = false,
    val modo: String = "",
    val titulo_estado: String = "",
    val detalle_recursos: String = "",
    val ram_requerida_pico_gb: Double = 0.0,
    val ram_libre_gb: Double = 0.0,
    val mc_activo: Boolean = false,
    val mismo_modelo: Boolean = false
)

data class MagiDeliberateRequest(
    val question: String,
    val melchior_model: String,
    val balthasar_model: String,
    val casper_model: String,
    val thinking_level: String = "bajo",
    val discussion_rounds: Int = 1,
    val reasoning_mode: String = "razonar",
    val session_id: String? = null
)

data class MagiRoundLog(
    val round: Int = 1,
    val melchior: String = "",
    val balthasar: String = "",
    val casper: String = ""
)

data class MagiNodeOpinion(
    val node: String = "",
    val aspect: String = "",
    val model: String = "",
    val initial_stance: String = "",
    val rebuttal: String = "",
    val vote: String = "APROBADO",
    val metrics: String = ""
)

data class MagiTurnRecord(
    val turn_number: Int = 0,
    val timestamp: String = "",
    val question: String = "",
    val thinking_level: String = "",
    val discussion_rounds: Int = 1,
    val rounds_log: List<MagiRoundLog> = emptyList(),
    val melchior: MagiNodeOpinion = MagiNodeOpinion(),
    val balthasar: MagiNodeOpinion = MagiNodeOpinion(),
    val casper: MagiNodeOpinion = MagiNodeOpinion(),
    val resolution: String = ""
)

data class MagiSessionSummary(
    val id: String = "",
    val title: String = "",
    val updated_at: String = "",
    val turn_count: Int = 0,
    val melchior_model: String = "",
    val balthasar_model: String = "",
    val casper_model: String = ""
)

data class MagiSessionListResp(
    val sessions: List<MagiSessionSummary> = emptyList()
)

data class MagiSessionDetail(
    val id: String = "",
    val title: String = "",
    val updated_at: String = "",
    val melchior_model: String = "",
    val balthasar_model: String = "",
    val casper_model: String = "",
    val session_memory: String = "",
    val turns: List<MagiTurnRecord> = emptyList()
)

data class MagiDeliberateResponse(
    val question: String = "",
    val thinking_level: String = "bajo",
    val discussion_rounds: Int = 1,
    val rounds_log: List<MagiRoundLog> = emptyList(),
    val resource_check: MagiCheckResponse = MagiCheckResponse(),
    val melchior: MagiNodeOpinion = MagiNodeOpinion(),
    val balthasar: MagiNodeOpinion = MagiNodeOpinion(),
    val casper: MagiNodeOpinion = MagiNodeOpinion(),
    val resolution: String = "",
    val session_id: String = "",
    val session_title: String = "",
    val turn_number: Int = 0,
    val turns: List<MagiTurnRecord> = emptyList()
)

interface HomelabApi {
    @GET("status")
    suspend fun getStatus(
        @Header("X-API-Key") apiKey: String
    ): StatusResponse

    @POST("control/{servicio}/{accion}")
    suspend fun controlService(
        @Header("X-API-Key") apiKey: String,
        @Path("servicio") servicio: String,
        @Path("accion") accion: String
    ): ControlResponse

    @GET("kavita/files")
    suspend fun getKavitaFiles(
        @Header("X-API-Key") apiKey: String
    ): KavitaFilesResponse

    @POST("login")
    suspend fun login(@Body request: LoginRequest): UserProfileResponse

    @GET("me")
    suspend fun getMe(@Header("X-API-Key") apiKey: String): UserProfileResponse

    // Endpoints IA Chat & Sistema MAGI
    @GET("ia/models")
    suspend fun getIaModels(
        @Header("X-API-Key") apiKey: String
    ): IaModelsResponse

    @POST("ia/load")
    suspend fun loadIaModel(
        @Header("X-API-Key") apiKey: String,
        @Body req: IaLoadRequest
    ): IaLoadResponse

    @POST("ia/unload")
    suspend fun unloadIaModel(
        @Header("X-API-Key") apiKey: String,
        @Body req: IaLoadRequest
    ): IaLoadResponse

    @GET("ia/chats")
    suspend fun getIaChats(
        @Header("X-API-Key") apiKey: String
    ): IaChatsListResponse

    @GET("ia/chats/{chatId}")
    suspend fun getIaChatDetail(
        @Header("X-API-Key") apiKey: String,
        @Path("chatId") chatId: String
    ): IaChatSession

    @DELETE("ia/chats/{chatId}")
    suspend fun deleteIaChat(
        @Header("X-API-Key") apiKey: String,
        @Path("chatId") chatId: String
    ): IaLoadResponse

    @POST("ia/chat/send")
    suspend fun sendIaChat(
        @Header("X-API-Key") apiKey: String,
        @Body req: IaChatSendRequest
    ): IaChatSession

    @POST("ia/magi/check")
    suspend fun checkMagiResources(
        @Header("X-API-Key") apiKey: String,
        @Body req: MagiCheckRequest
    ): MagiCheckResponse

    @POST("ia/magi/deliberate")
    suspend fun deliberateMagi(
        @Header("X-API-Key") apiKey: String,
        @Body req: MagiDeliberateRequest
    ): MagiDeliberateResponse

    // Sesiones persistentes MAGI (3x IA)
    @GET("ia/magi/sessions")
    suspend fun getMagiSessions(
        @Header("X-API-Key") apiKey: String
    ): MagiSessionListResp

    @GET("ia/magi/sessions/{sessionId}")
    suspend fun getMagiSessionDetail(
        @Header("X-API-Key") apiKey: String,
        @Path("sessionId") sessionId: String
    ): MagiSessionDetail

    @DELETE("ia/magi/sessions/{sessionId}")
    suspend fun deleteMagiSession(
        @Header("X-API-Key") apiKey: String,
        @Path("sessionId") sessionId: String
    ): IaLoadResponse
}

object ApiClient {
    private var cachedUrl: String = ""
    private var cachedApi: HomelabApi? = null

    val sharedOkHttp: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.SECONDS) // Sin corte por tiempo para debates MAGI multi-ronda
            .writeTimeout(30, TimeUnit.SECONDS)
            .pingInterval(20, TimeUnit.SECONDS)
            .build()
    }

    fun getService(baseUrl: String): HomelabApi {
        val cleanUrl = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        if (cachedApi == null || cachedUrl != cleanUrl) {
            cachedUrl = cleanUrl
            cachedApi = Retrofit.Builder()
                .baseUrl(cleanUrl)
                .client(sharedOkHttp)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(HomelabApi::class.java)
        }
        return cachedApi!!
    }
}