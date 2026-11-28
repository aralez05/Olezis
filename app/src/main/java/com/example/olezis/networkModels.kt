package com.example.olezis

import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import java.util.concurrent.TimeUnit
import retrofit2.http.Body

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
}

object ApiClient {
    private var cachedUrl: String = ""
    private var cachedApi: HomelabApi? = null

    val sharedOkHttp: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(50, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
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