package si.jan.apphub.network

import kotlinx.serialization.Serializable
import si.jan.apphub.model.ProbeStatus

@Serializable
data class ProbeReading(
    val url: String,
    val time: Long,
    val code: Int? = null,
    val latency: Long = 0,
    val error: String? = null,
    val tls: Boolean = false
) {
    fun status(): ProbeStatus = if (code != null) ProbeStatus.Online(latency, code)
        else ProbeStatus.Offline(error.orEmpty(), tls)

    fun fresh(now: Long) = now - time in 0 until FRESH_MS

    companion object {
        const val FRESH_MS = 60_000L
        fun from(url: String, status: ProbeStatus, now: Long): ProbeReading = when (status) {
            is ProbeStatus.Online -> ProbeReading(url, now, status.httpCode, status.latencyMs)
            is ProbeStatus.Offline -> ProbeReading(url, now, error = status.reason, tls = status.isTlsError)
            else -> error("Manjka rezultat preverjanja")
        }
    }
}
