package com.brahma.omega.evolution

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Field-level AES-GCM encryption for Room payloads. Metadata columns are deliberately minimal. */
internal class BrainPayloadCipher {
    fun encrypt(plain: ByteArray, context: String): ByteArray {
        require(plain.size <= MAX_PAYLOAD_BYTES)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        cipher.updateAAD(context.toByteArray(Charsets.UTF_8))
        val encrypted = cipher.doFinal(plain)
        return ByteBuffer.allocate(IV_SIZE + encrypted.size).put(cipher.iv).put(encrypted).array()
    }

    fun decrypt(packed: ByteArray, context: String): ByteArray {
        require(packed.size in (IV_SIZE + TAG_SIZE + 1)..(MAX_PAYLOAD_BYTES + IV_SIZE + TAG_SIZE))
        val iv = packed.copyOfRange(0, IV_SIZE)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(context.toByteArray(Charsets.UTF_8))
        return cipher.doFinal(packed.copyOfRange(IV_SIZE, packed.size))
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }

    private companion object {
        const val KEY_ALIAS = "jarvis_omega_brain_payload_v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
        const val TAG_SIZE = 16
        const val TAG_BITS = 128
        const val MAX_PAYLOAD_BYTES = 64 * 1024
    }
}
