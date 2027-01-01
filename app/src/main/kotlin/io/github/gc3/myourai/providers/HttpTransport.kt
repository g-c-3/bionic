package io.github.gc3.myourai.providers

import java.io.BufferedReader
import java.io.Closeable
import java.io.IOException

class HttpReply(
    val status: Int,
    val retryAfterSeconds: Int?,
    val body: BufferedReader,
    private val onClose: () -> Unit = {},
) : Closeable {
    override fun close() = onClose()
}

fun interface HttpTransport {
    @Throws(IOException::class)
    fun post(url: String, headers: Map<String, String>, body: String): HttpReply
}

/** A plain look-up, which sends no body. */
fun interface HttpProbe {
    @Throws(IOException::class)
    fun get(url: String, headers: Map<String, String>): HttpReply
}
