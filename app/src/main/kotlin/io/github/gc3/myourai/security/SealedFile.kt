package io.github.gc3.myourai.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import java.io.File
import java.io.FileNotFoundException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val STORE = "AndroidKeyStore"
private const val MODE = "AES/GCM/NoPadding"
private const val IV_BYTES = 12

/** One AES-GCM file under a key that stays in Android Keystore (decision 28). */
class SealedFile(private val path: File, private val alias: String) {
    private val file = AtomicFile(path)

    /** Null when nothing was saved. Throws when what was saved cannot be read. */
    fun read(): ByteArray? {
        val bytes = try {
            file.readFully()
        } catch (e: FileNotFoundException) {
            return null
        }
        val cipher = Cipher.getInstance(MODE)
        cipher.init(Cipher.DECRYPT_MODE, checkNotNull(savedKey()), GCMParameterSpec(128, bytes, 0, IV_BYTES))
        return cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES)
    }

    fun delete() {
        file.delete()
        check(!path.exists()) { "file not deleted" }
    }

    /** All or nothing. */
    fun write(plain: ByteArray) {
        val cipher = Cipher.getInstance(MODE)
        cipher.init(Cipher.ENCRYPT_MODE, savedKey() ?: newKey())
        val bytes = cipher.iv + cipher.doFinal(plain)
        val out = file.startWrite()
        try {
            out.write(bytes)
            file.finishWrite(out)
        } catch (e: Exception) {
            file.failWrite(out)
            throw e
        }
    }

    private fun savedKey(): SecretKey? =
        KeyStore.getInstance(STORE).apply { load(null) }.getKey(alias, null) as SecretKey?

    private fun newKey(): SecretKey {
        val spec = KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build()
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE)
        generator.init(spec)
        return generator.generateKey()
    }
}
