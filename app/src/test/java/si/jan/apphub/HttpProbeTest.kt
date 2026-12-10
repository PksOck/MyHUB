package si.jan.apphub

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import si.jan.apphub.model.ProbeStatus
import si.jan.apphub.network.HealthChecker
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

class HttpProbeTest {
    @Test fun headFallbackChecksTheConfiguredPathAndReportsLoginOrFailure() {
        val requests = mutableListOf<String>()
        ServerSocket(0, 4, InetAddress.getByName("127.0.0.1")).use { listener ->
            listener.soTimeout = 5000
            val server = thread {
                for (response in listOf("405 Method Not Allowed", "403 Forbidden", "503 Unavailable")) {
                    listener.accept().use { socket ->
                        val reader = socket.getInputStream().bufferedReader()
                        requests += reader.readLine()
                        while (!reader.readLine().isNullOrEmpty()) { /* drain headers */ }
                        socket.getOutputStream().write("HTTP/1.1 $response\r\nConnection: close\r\nContent-Length: 0\r\n\r\n".toByteArray())
                    }
                }
            }
            val checker = HealthChecker()
            runBlocking {
                val url = "http://127.0.0.1:${listener.localPort}/app?q=1"
                assertEquals(403, (checker.probe(url) as ProbeStatus.Online).httpCode)
                assertEquals(ProbeStatus.Offline("HTTP 503"), checker.probe(url))
            }
            server.join(5000)
            assertEquals(listOf("HEAD", "GET", "HEAD").map { "$it /app?q=1 HTTP/1.1" }, requests)
        }
    }
}
