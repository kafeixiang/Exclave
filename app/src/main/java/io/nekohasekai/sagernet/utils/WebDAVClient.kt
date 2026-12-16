package io.nekohasekai.sagernet.utils

import io.nekohasekai.sagernet.SagerNet
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.ktx.USER_AGENT
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.ProtocolException
import java.net.Proxy
import java.net.URL
import java.net.URLEncoder
import kotlin.io.encoding.Base64

object WebDAVClient {

    fun validateServerUrl(rawServer: String): String {
        val baseUrl = rawServer.trimEnd('/')
        if (!baseUrl.startsWith("http://", ignoreCase = true) &&
            !baseUrl.startsWith("https://", ignoreCase = true)
        ) {
            throw IllegalArgumentException("Invalid server URL: must start with http:// or https://")
        }
        return baseUrl
    }

    fun basicAuthHeader(username: String, password: String): String {
        return "Basic " + Base64.encode("$username:$password".toByteArray())
    }

    fun encodeSegment(segment: String): String {
        return URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
    }

    fun buildDirectoryUrl(baseUrl: String, relativePath: String): String {
        var url = baseUrl.trimEnd('/')
        for (segment in relativePath.split('/').filter { it.isNotEmpty() }) {
            url += "/" + encodeSegment(segment)
        }
        return url
    }

    inline fun <T> execute(
        urlString: String,
        method: String,
        credentials: String?,
        configure: (HttpURLConnection) -> Unit = {},
        block: (HttpURLConnection) -> T,
    ): T {
        val conn = openConnection(urlString, method, credentials)
        try {
            configure(conn)
            return block(conn)
        } finally {
            conn.disconnect()
        }
    }

    fun openConnection(urlString: String, method: String, credentials: String?): HttpURLConnection {
        val url = URL(urlString)
        val conn = if (SagerNet.started && DataStore.startedProfile > 0) {
            url.openConnection(
                Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", DataStore.socksPort))
            ) as HttpURLConnection
        } else {
            url.openConnection() as HttpURLConnection
        }
        conn.connectTimeout = 15000
        conn.readTimeout = 15000
        setHttpMethod(conn, method)
        conn.setRequestProperty("User-Agent", USER_AGENT)
        if (!credentials.isNullOrEmpty()) {
            conn.setRequestProperty("Authorization", credentials)
        }
        return conn
    }

    private fun setHttpMethod(conn: HttpURLConnection, method: String) {
        try {
            conn.requestMethod = method
        } catch (_: ProtocolException) {
            runCatching {
                val target = runCatching {
                    conn.javaClass.getDeclaredField("delegate").apply { isAccessible = true }.get(conn)
                }.getOrDefault(conn)
                HttpURLConnection::class.java.getDeclaredField("method")
                    .apply { isAccessible = true }
                    .set(target, method)
            }
        }
    }
}
