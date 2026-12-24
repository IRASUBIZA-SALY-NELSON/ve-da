package rw.vedalabs.security.momo.check

import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import rw.vedalabs.security.momo.BuildConfig

/**
 * The phone's only door to the analysis engine. The UI depends on this interface, so moving
 * the engine can be swapped (or faked in tests) without touching any screen.
 */
interface VedaApi {
    suspend fun check(kind: CheckKind, content: String): Result<Verdict>

    /** The user chose to report a confirmed scam: the only time text is kept by the server. */
    suspend fun report(kind: CheckKind, content: String): Result<Unit>
}

object VedaApis {
    /** The only analysis path: the cloud engine. There is no on-phone fallback rule set. */
    fun default(): VedaApi = RemoteVedaApi(BuildConfig.API_BASE_URL)
}

/**
 * HTTP client for the cloud contract (API_CONTRACT.md): POST {base}v1/analyze. Kept small and strict.
 */
class RemoteVedaApi(private val baseUrl: String) : VedaApi {

    @Serializable private data class RequestDto(val kind: String, val content: String, val locale: String)
    @Serializable private data class DecodedDto(val type: String, val destination: String, val amountRwf: Long? = null)
    @Serializable private data class VerdictDto(
        val level: String,
        val risk: Int,
        val reasons: List<String> = emptyList(),
        val decoded: DecodedDto? = null,
    )

    private val json = Json { ignoreUnknownKeys = true }
    private val client = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .callTimeout(8, TimeUnit.SECONDS)
        .build()

    override suspend fun check(kind: CheckKind, content: String): Result<Verdict> = withContext(Dispatchers.IO) {
        runCatching {
            val body = json.encodeToString(
                RequestDto.serializer(),
                RequestDto(kind.name, content.take(MAX_INPUT), Locale.getDefault().language),
            ).toRequestBody("application/json".toMediaType())
            val request = Request.Builder().url("${baseUrl}v1/analyze").post(body).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                val dto = json.decodeFromString(VerdictDto.serializer(), response.body?.string().orEmpty())
                dto.toVerdict()
            }
        }
    }

    override suspend fun report(kind: CheckKind, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val body = json.encodeToString(
                RequestDto.serializer(),
                RequestDto(kind.name, content.take(MAX_INPUT), Locale.getDefault().language),
            ).toRequestBody("application/json".toMediaType())
            val request = Request.Builder().url("${baseUrl}v1/reports").post(body).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            }
        }
    }

    private fun VerdictDto.toVerdict() = Verdict(
        level = RiskLevel.entries.firstOrNull { it.name.equals(level, ignoreCase = true) } ?: RiskLevel.UNKNOWN,
        risk = risk.coerceIn(0, 100),
        // A newer server may send codes this app version doesn't know yet: skip them quietly.
        reasons = reasons.mapNotNull { code -> ReasonCode.entries.firstOrNull { it.name == code } },
        decoded = decoded?.let { d ->
            DecodedType.entries.firstOrNull { it.name.equals(d.type, ignoreCase = true) }
                ?.let { Decoded(it, d.destination, d.amountRwf) }
        },
    )
}
