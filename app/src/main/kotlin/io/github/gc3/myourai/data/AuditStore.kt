package io.github.gc3.myourai.data

import android.content.Context
import io.github.gc3.myourai.security.SealedFile
import java.io.File

/** The activity log, encrypted in its own file. Throws when what is saved cannot be read. */
class AuditStore(context: Context) {
    private val file = SealedFile(File(context.noBackupFilesDir, "audit.sealed"), "audit")

    fun load(): AuditLog = file.read()?.let { AuditLog.decode(it.decodeToString()) } ?: AuditLog()

    fun add(entry: LogEntry) = file.write(load().add(entry).encode().encodeToByteArray())

    fun clear() = file.delete()
}
