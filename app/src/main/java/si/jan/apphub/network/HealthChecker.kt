package si.jan.apphub.network

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import si.jan.apphub.model.HubLogic
import si.jan.apphub.model.ProbeStatus
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLHandshakeException

class HealthChecker {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(1500, TimeUnit.MILLISECONDS)
        .readTimeout(1500, TimeUnit.MILLISECONDS)
        .writeTimeout(1500, TimeUnit.MILLISECONDS)
        .callTimeout(2200, TimeUnit.MILLISECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .build()

    suspend fun probe(url: String): ProbeStatus = withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext ProbeStatus.Offline("Manjka URL")

        val startedNanos = System.nanoTime()
        try {
            val headReq = Request.Builder()
                .url(url)
                .head()
                .header("User-Agent", "MyHub-Android/1.2")
                .build()

            val code = client.newCall(headReq).execute().use { response ->
                if (response.code == 405 || response.code == 501) {
                    val getReq = Request.Builder()
                        .url(url)
                        .get()
                        .header("User-Agent", "MyHub-Android/1.2")
                        .build()
                    client.newCall(getReq).execute().use { it.code }
                } else {
                    response.code
                }
            }

            val latencyMs = ((System.nanoTime() - startedNanos) / 1_000_000L).coerceAtLeast(1L)
            if (HubLogic.isHttpCodeOnline(code)) {
                ProbeStatus.Online(latencyMs = latencyMs, httpCode = code)
            } else {
                ProbeStatus.Offline("HTTP $code")
            }
        } catch (_: javax.net.ssl.SSLPeerUnverifiedException) {
            ProbeStatus.Offline("Identiteta strežnika TLS ni potrjena", isTlsError = true)
        } catch (_: SSLHandshakeException) {
            ProbeStatus.Offline("TLS napaka certifikata", isTlsError = true)
        } catch (_: SocketTimeoutException) {
            ProbeStatus.Offline("Časovna omejitev")
        } catch (_: UnknownHostException) {
            ProbeStatus.Offline("DNS nedosegljiv")
        } catch (_: ConnectException) {
            ProbeStatus.Offline("Port zaprt")
        } catch (_: IllegalArgumentException) {
            ProbeStatus.Offline("Neveljaven URL")
        } catch (e: Exception) {
            ProbeStatus.Offline(e.javaClass.simpleName.ifBlank { "Napaka povezave" })
        }
    }
}

object TailscaleMonitor {
    private const val TAILSCALE_PACKAGE = "com.tailscale.ipn"

    @Suppress("DEPRECATION")
    fun isVpnActive(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val activeCaps = cm.activeNetwork?.let { cm.getNetworkCapabilities(it) }
        if (activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true) {
            return true
        }
        return cm.allNetworks.any { network ->
            cm.getNetworkCapabilities(network)
                ?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        }
    }

    fun isTailscaleInstalled(context: Context): Boolean {
        return try {
            context.packageManager.getPackageInfo(TAILSCALE_PACKAGE, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun openTailscaleOrVpnSettings(context: Context) {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(TAILSCALE_PACKAGE)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
        } else {
            val vpnIntent = Intent(Settings.ACTION_VPN_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(vpnIntent) }
        }
    }
}
