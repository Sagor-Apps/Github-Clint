package dev.sagor.gitx.util

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import dev.sagor.gitx.domain.model.AccountSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class SecureTokenStore(context: Context) {

    private val prefs = context.getSharedPreferences("gitglass_secure_vault", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _accounts = MutableStateFlow<List<AccountSession>>(emptyList())
    val accounts: StateFlow<List<AccountSession>> = _accounts.asStateFlow()

    private val _activeAccount = MutableStateFlow<AccountSession?>(null)
    val activeAccount: StateFlow<AccountSession?> = _activeAccount.asStateFlow()

    init {
        reloadFromVault()
    }

    private fun createNewKey(): SecretKey {
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun getOrCreateKey(forceRegenerate: Boolean = false): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (forceRegenerate) {
            runCatching { ks.deleteEntry(KEY_ALIAS) }
        } else {
            ks.getKey(KEY_ALIAS, null)?.let { return it as SecretKey }
        }
        return createNewKey()
    }

    private fun encrypt(plainText: String): String {
        return runCatching {
            encryptWithKeyStore(plainText, forceRegenerate = false)
        }.recoverCatching {
            encryptWithKeyStore(plainText, forceRegenerate = true)
        }.getOrElse {
            FALLBACK_PREFIX + Base64.encodeToString(plainText.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        }
    }

    private fun encryptWithKeyStore(plainText: String, forceRegenerate: Boolean): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey(forceRegenerate))
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(1 + iv.size + cipherBytes.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(cipherBytes, 0, combined, 1 + iv.size, cipherBytes.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String? {
        if (encoded.startsWith(FALLBACK_PREFIX)) {
            return runCatching {
                val bytes = Base64.decode(encoded.removePrefix(FALLBACK_PREFIX), Base64.NO_WRAP)
                String(bytes, Charsets.UTF_8)
            }.getOrNull()
        }
        return runCatching {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            if (combined.isEmpty()) return null
            val ivLen = combined[0].toInt() and 0xff
            if (ivLen <= 0 || 1 + ivLen > combined.size) return null
            val iv = combined.copyOfRange(1, 1 + ivLen)
            val cipherBytes = combined.copyOfRange(1 + ivLen, combined.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(forceRegenerate = false), GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        }.getOrNull()
    }

    companion object {
        private const val KEY_ALIAS = "gitglass_token_aes_key"
        private const val FALLBACK_PREFIX = "FALLBACK:"
    }

    private fun reloadFromVault() {
        val raw = prefs.getString("encrypted_accounts", null)
        val decrypted = raw?.let(::decrypt)
        val list = if (!decrypted.isNullOrBlank()) {
            runCatching { json.decodeFromString<List<AccountSession>>(decrypted) }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        _accounts.value = list
        val activeId = prefs.getLong("active_account_id", -1L)
        _activeAccount.value = list.find { it.id == activeId } ?: list.firstOrNull()
    }

    private fun persist(list: List<AccountSession>, activeId: Long?) {
        val encrypted = encrypt(json.encodeToString(list))
        prefs.edit()
            .putString("encrypted_accounts", encrypted)
            .putLong("active_account_id", activeId ?: -1L)
            .apply()
        _accounts.value = list
        _activeAccount.value = list.find { it.id == activeId } ?: list.firstOrNull()
    }

    fun saveAccount(session: AccountSession) {
        val updated = _accounts.value.filterNot { it.id == session.id && it.baseUrl == session.baseUrl } + session
        persist(updated, session.id)
    }

    fun switchAccount(accountId: Long) {
        val target = _accounts.value.find { it.id == accountId } ?: return
        prefs.edit().putLong("active_account_id", target.id).apply()
        _activeAccount.value = target
    }

    fun removeAccount(accountId: Long) {
        val remaining = _accounts.value.filterNot { it.id == accountId }
        val nextActive = if (_activeAccount.value?.id == accountId) remaining.firstOrNull()?.id else _activeAccount.value?.id
        persist(remaining, nextActive)
    }

    fun setPin(pin: String?) {
        if (pin.isNullOrBlank()) {
            prefs.edit().remove("app_pin_hash").apply()
        } else {
            val hash = MessageDigest.getInstance("SHA-256")
                .digest(pin.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            prefs.edit().putString("app_pin_hash", hash).apply()
        }
    }

    fun hasPin(): Boolean = !prefs.getString("app_pin_hash", null).isNullOrBlank()

    fun verifyPin(pin: String): Boolean {
        val saved = prefs.getString("app_pin_hash", null) ?: return false
        val hash = MessageDigest.getInstance("SHA-256")
            .digest(pin.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return saved == hash
    }
}
