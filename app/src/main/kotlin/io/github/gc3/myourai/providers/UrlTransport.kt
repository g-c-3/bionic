package io.github.gc3.myourai.providers

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** The app's only network code (connection register 1). */
class UrlTransport : HttpTransport {
    override fun post(url: String, headers: Map<String, String>, body: String): HttpReply {
        if (!url.startsWith("https://")) throw IOException("HTTPS only")
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            // A redirect could carry the key to another address.
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 15_000
            connection.readTimeout = 120_000
            connection.doOutput = true
            headers.forEach(connection::setRequestProperty)
            connection.outputStream.use { it.write(body.toByteArray()) }
            val status = connection.responseCode
            val stream = if (status < 400) connection.inputStream else connection.errorStream
            return HttpReply(
                status,
                connection.getHeaderField("Retry-After")?.toIntOrNull(),
                (stream ?: "".byteInputStream()).bufferedReader(),
                connection::disconnect,
            )
        } catch (e: Exception) {
            connection.disconnect()
            throw e
        }
    }
}
