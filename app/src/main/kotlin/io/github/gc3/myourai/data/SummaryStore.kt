package io.github.gc3.myourai.data

import android.content.Context
import io.github.gc3.myourai.agent.Summary
import io.github.gc3.myourai.security.SealedFile
import java.io.File

/** The summary of older chat, encrypted in its own file. Throws when what is saved cannot be used. */
class SummaryStore(context: Context) {
    private val file = SealedFile(File(context.noBackupFilesDir, "summary.sealed"), "summary")

    fun load(): Summary? = file.read()?.let { Summary.decode(it.decodeToString()) }

    fun save(summary: Summary) = file.write(summary.encode().encodeToByteArray())

    fun delete() = file.delete()
}
