package io.github.gc3.myourai.data

import android.content.Context
import io.github.gc3.myourai.security.SealedFile
import java.io.File

/** Each note file encrypted on its own. */
class SealedNoteFiles(context: Context) : NoteFiles {
    private val folder = File(context.noBackupFilesDir, "notes")

    private fun file(name: String) = SealedFile(File(folder, "$name.sealed"), "notes")

    override fun read(name: String): String? = file(name).read()?.decodeToString()

    override fun write(name: String, text: String) {
        folder.mkdirs()
        file(name).write(text.encodeToByteArray())
    }

    override fun delete(name: String) = file(name).delete()
}

fun noteBook(context: Context) = NoteBook(SealedNoteFiles(context.applicationContext))
