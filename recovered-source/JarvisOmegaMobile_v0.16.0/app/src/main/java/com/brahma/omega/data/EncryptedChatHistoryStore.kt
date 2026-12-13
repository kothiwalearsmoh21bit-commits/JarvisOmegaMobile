package com.brahma.omega.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Encrypted, bounded local conversation history. Corrupt data is never silently overwritten. */
class EncryptedChatHistoryStore(context: Context) {
    private val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    fun load(): List<ChatMessage> {
        val encoded = preferences.getString(STORAGE_KEY, null) ?: return emptyList()
        try {
            val packed = Base64.decode(encoded, Base64.NO_WRAP)
            require(packed.size in (IV_BYTES + TAG_BYTES + 1)..MAX_PACKED_BYTES) { "Invalid encrypted history size." }
            val iv = packed.copyOfRange(0, IV_BYTES)
            val ciphertext = packed.copyOfRange(IV_BYTES, packed.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(TAG_BITS, iv))
            cipher.updateAAD(AAD)
            val plaintext = cipher.doFinal(ciphertext)
            require(plaintext.size <= MAX_PLAINTEXT_BYTES) { "Saved conversation is too large." }
            val array = JSONArray(String(plaintext, Charsets.UTF_8))
            require(array.length() <= MAX_MESSAGES) { "Saved conversation contains too many messages." }
            return (0 until array.length()).map { index ->
                val item = array.getJSONObject(index)
                val role = item.getString("role")
                val text = item.getString("text")
                require(role == "user" || role == "assistant") { "Saved conversation contains an invalid role." }
                require(text.isNotBlank() && text.length <= MAX_MESSAGE_CHARS) { "Saved conversation contains an invalid message." }
                ChatMessage(role, text)
            }
        } catch (e: Exception) {
            throw IllegalStateException(
                "Saved chat history could not be decrypted or validated. Existing data was preserved; clear history explicitly to replace it.",
                e
            )
        }
    }

    fun save(messages: List<ChatMessage>) {
        val bounded = messages.takeLast(MAX_MESSAGES)
        val array = JSONArray()
        bounded.forEach { message ->
            require(message.role == "user" || message.role == "assistant") { "Unsupported conversation role." }
            require(message.text.isNotBlank() && message.text.length <= MAX_MESSAGE_CHARS) { "Message is outside the local history limits." }
            array.put(JSONObject().put("role", message.role).put("text", message.text))
        }
        val plaintext = array.toString().toByteArray(Charsets.UTF_8)
        require(plaintext.size <= MAX_PLAINTEXT_BYTES) { "Conversation is too large to save locally." }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        cipher.updateAAD(AAD)
        val encrypted = cipher.doFinal(plaintext)
        val packed = cipher.iv + encrypted
        require(packed.size <= MAX_PACKED_BYTES) { "Encrypted conversation is too large." }
        check(preferences.edit().putString(STORAGE_KEY, Base64.encodeToString(packed, Base64.NO_WRAP)).commit()) {
            "Could not save encrypted conversation history."
        }
    }

    fun clear() {
        check(preferences.edit().remove(STORAGE_KEY).commit()) { "Could not delete saved conversation history." }
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val PREFERENCES = "brahma_encrypted_chat_history"
        const val STORAGE_KEY = "encrypted_messages_v1"
        const val KEY_ALIAS = "brahma_omega_chat_history_v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BYTES = 16
        const val TAG_BITS = 128
        const val MAX_MESSAGES = 200
        const val MAX_MESSAGE_CHARS = 24_000
        const val MAX_PLAINTEXT_BYTES = 4_500_000
        const val MAX_PACKED_BYTES = 4_600_000
        val AAD = "JARVIS_OMEGA_CHAT_HISTORY_V1".toByteArray(Charsets.UTF_8)
    }
}
