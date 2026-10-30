package com.signswipe.app.adapter.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.signswipe.core.port.AiKeyStore
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * v1.10 FR-182 / SEC-06: the learner's own AI key, encrypted with an AES-256-GCM key that lives in the Android
 * Keystore (it never leaves the secure hardware). Only the cipher text is in app storage, and that file is excluded
 * from backups, so the key is not copied off the phone.
 */
class KeystoreAiKeyStore(context: Context) : AiKeyStore {
    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    override fun get(): String? = prefs.getString(VALUE, null)?.let { stored ->
        runCatching {
            val raw = Base64.decode(stored, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORM)
            cipher.init(Cipher.DECRYPT_MODE, secret(), GCMParameterSpec(128, raw, 0, IV))
            String(cipher.doFinal(raw, IV, raw.size - IV), Charsets.UTF_8)
        }.getOrNull()
    }

    override fun set(key: String) {
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(Cipher.ENCRYPT_MODE, secret())
        val out = cipher.iv + cipher.doFinal(key.toByteArray(Charsets.UTF_8))
        prefs.edit().putString(VALUE, Base64.encodeToString(out, Base64.NO_WRAP)).apply()
    }

    override fun clear() { prefs.edit().remove(VALUE).apply() }

    private fun secret(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    private companion object {
        const val FILE = "ai_key"
        const val VALUE = "k"
        const val ALIAS = "signswipe_ai_key"
        const val TRANSFORM = "AES/GCM/NoPadding"
        const val IV = 12
    }
}
