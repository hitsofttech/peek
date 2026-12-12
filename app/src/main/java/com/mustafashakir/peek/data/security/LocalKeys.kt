package com.mustafashakir.peek.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** One non-exportable device key. The encrypted token is bound to its service via GCM AAD. */
internal class LocalKeys(context: Context, storeName: String = "vista_keys") {
    private val name = "GITHUB"
    private val prefs = (context.applicationContext ?: context)
        .getSharedPreferences(storeName, Context.MODE_PRIVATE)

    fun has() = prefs.contains(name)

    suspend fun save(value: String) = withContext(Dispatchers.IO) { put(value) }

    fun put(value: String) {
        val token = value.trim()
        if (token.isEmpty()) {
            check(prefs.edit().remove(name).commit())
            return
        }
        require(token.length <= 512 && token.all { it.code in 33..126 })
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secret())
        cipher.updateAAD(name.toByteArray())
        val blob = cipher.iv + cipher.doFinal(token.toByteArray())
        check(prefs.edit().putString(name, Base64.encodeToString(blob, Base64.NO_WRAP)).commit())
    }

    fun get(): String? {
        val blob = Base64.decode(prefs.getString(name, null) ?: return null, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secret(), GCMParameterSpec(128, blob, 0, 12))
        cipher.updateAAD(name.toByteArray())
        return String(cipher.doFinal(blob, 12, blob.size - 12), Charsets.UTF_8)
    }

    private fun secret(): SecretKey = synchronized(LocalKeys::class.java) {
        val alias = "vista.tokens.v1"
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        store.getKey(alias, null) as? SecretKey ?: KeyGenerator.getInstance("AES", "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build())
            generateKey()
        }
    }
}
