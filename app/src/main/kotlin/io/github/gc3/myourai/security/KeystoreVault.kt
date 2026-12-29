package io.github.gc3.myourai.security

import android.content.Context
import java.io.File

/** The provider keys, sealed (decision 28). */
class KeystoreVault(context: Context) : KeyVault {
    private val file = SealedFile(File(context.noBackupFilesDir, "keys.bin"), "provider-keys")

    override fun load(): KeyBook = file.read()?.let { KeyBook.decode(it.decodeToString()) } ?: KeyBook()

    override fun save(book: KeyBook) = file.write(book.encode().encodeToByteArray())
}
