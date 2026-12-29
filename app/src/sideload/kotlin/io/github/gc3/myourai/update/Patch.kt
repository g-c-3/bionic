package io.github.gc3.myourai.update

import java.io.DataInputStream
import java.security.MessageDigest
import java.util.zip.GZIPInputStream

private const val MAGIC = 0x4D595031 // "MYP1"
private const val MAX_SIZE = 100 * 1024 * 1024
private const val COPY = 1
private const val NEW = 2
private const val END = 0

/**
 * Rebuilds the new APK from the installed one and a patch made by tools/make_patch.py.
 * Throws on anything that does not give exactly the released file.
 */
fun applyPatch(old: ByteArray, patch: ByteArray): ByteArray {
    val header = DataInputStream(patch.inputStream())
    require(header.readInt() == MAGIC)
    val size = header.readInt()
    require(size in 1..MAX_SIZE)
    val digest = ByteArray(32).also(header::readFully)
    val body = DataInputStream(GZIPInputStream(header).buffered())
    val new = ByteArray(size)
    var at = 0
    while (true) {
        val step = body.readUnsignedByte()
        if (step == END) break
        require(step == COPY || step == NEW)
        val start = if (step == COPY) body.readInt() else 0
        val length = body.readInt()
        require(length >= 0 && length <= size - at)
        body.readFully(new, at, length)
        if (step == COPY) {
            require(start >= 0 && start <= old.size - length)
            for (i in 0 until length) new[at + i] = (new[at + i] + old[start + i]).toByte()
        }
        at += length
    }
    require(at == size)
    require(MessageDigest.getInstance("SHA-256").digest(new).contentEquals(digest))
    return new
}
