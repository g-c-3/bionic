package io.github.gc3.myourai.data

import android.content.Context
import io.github.gc3.myourai.security.SealedFile
import java.io.File

/** The memory, encrypted in its own file. Throws when what is saved cannot be read. */
class MemoryStore(context: Context) {
    private val file = SealedFile(File(context.noBackupFilesDir, "memory.sealed"), "memory")

    fun load(): Memory = file.read()?.let { Memory.decode(it.decodeToString()) } ?: Memory()

    fun save(memory: Memory) = file.write(memory.encode().encodeToByteArray())
}
