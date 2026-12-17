package com.rocha.jancarlauncher.spotify

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.rocha.jancarlauncher.BuildConfig
import kotlinx.coroutines.flow.MutableSharedFlow
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Retorno do login (`myacar://spotify-callback?code=...`): a MainActivity entrega a URI aqui e a tela do
 * Spotify, se estiver aberta, consome. Se o processo tiver morrido durante o login, a URI fica guardada em
 * [pending] para a tela pegar quando abrir.
 */
object SpotifyCallbackBus {
    val events = MutableSharedFlow<String>(extraBufferCapacity = 1)

    @Volatile
    var pending: String? = null

    fun deliver(uri: String) {
        pending = uri
        events.tryEmit(uri)
    }

    fun consumePending(): String? = pending.also { pending = null }
}

/**
 * Login do Spotify dentro do Mya Car (OAuth 2.0 + PKCE, sem segredo de cliente):
 *
 * - O Client ID vem do build ([BuildConfig.SPOTIFY_CLIENT_ID]) ou do que a usuária colar na tela
 *   (guardado nas preferências; Client ID não é segredo). Sem Client ID, a tela explica o passo que falta.
 * - Access/refresh token ficam cifrados com AES-256/GCM no AndroidKeyStore (mesmo padrão do PIN técnico);
 *   nunca vão para log, relatório ou tela.
 * - A senha do Spotify é digitada só na página oficial do Spotify, aberta no navegador — nunca no Mya Car.
 */
class SpotifyAuth(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Client ID em uso: o colado na tela tem prioridade sobre o do build. Vazio = ainda não configurado. */
    val clientId: String
        get() = prefs.getString(KEY_CLIENT_ID, null)?.trim()?.takeIf { it.isNotEmpty() }
            ?: BuildConfig.SPOTIFY_CLIENT_ID.trim()

    fun saveClientId(id: String) {
        prefs.edit().putString(KEY_CLIENT_ID, id.trim()).apply()
    }

    val isLoggedIn: Boolean get() = refreshToken() != null

    /** URL de autorização para abrir no navegador; guarda verifier/state para conferir a volta. */
    fun beginLogin(): String? {
        val id = clientId.takeIf { it.isNotEmpty() } ?: return null
        val random = SecureRandom()
        val verifier = SpotifyPkce.verifier(ByteArray(48).also(random::nextBytes))
        val state = SpotifyPkce.base64Url(ByteArray(16).also(random::nextBytes))
        // commit(): se o processo morrer com o navegador aberto, o verifier precisa sobreviver.
        prefs.edit().putString(KEY_VERIFIER, verifier).putString(KEY_STATE, state).commit()
        return SpotifyConfig.authorizeUrl(id, SpotifyPkce.challenge(verifier), state)
    }

    /** Confere a volta do login e devolve o código de autorização; null se não confere ou foi cancelado. */
    fun codeFromCallback(uri: String): String? {
        val params = uri.substringAfter('?', "").split('&')
            .mapNotNull { part ->
                val kv = part.split('=', limit = 2)
                if (kv.size == 2) kv[0] to java.net.URLDecoder.decode(kv[1], "UTF-8") else null
            }.toMap()
        if (params.containsKey("error")) return null
        val expectedState = prefs.getString(KEY_STATE, null)
        if (expectedState == null || params["state"] != expectedState) return null
        return params["code"]?.takeIf { it.isNotBlank() }
    }

    val codeVerifier: String? get() = prefs.getString(KEY_VERIFIER, null)

    fun saveTokens(accessToken: String, refreshToken: String?, expiresInSeconds: Long) {
        val e = prefs.edit()
            .putString(KEY_ACCESS, encrypt(accessToken))
            .putLong(KEY_EXPIRES_AT, System.currentTimeMillis() + expiresInSeconds * 1000)
            .remove(KEY_VERIFIER).remove(KEY_STATE)
        if (!refreshToken.isNullOrBlank()) e.putString(KEY_REFRESH, encrypt(refreshToken))
        e.commit()
    }

    /** Access token válido (com 1 min de folga); null = precisa renovar ou logar de novo. */
    fun validAccessToken(): String? {
        val expiresAt = prefs.getLong(KEY_EXPIRES_AT, 0L)
        if (System.currentTimeMillis() > expiresAt - 60_000) return null
        return prefs.getString(KEY_ACCESS, null)?.let { runCatching { decrypt(it) }.getOrNull() }
    }

    fun refreshToken(): String? =
        prefs.getString(KEY_REFRESH, null)?.let { runCatching { decrypt(it) }.getOrNull() }

    /** Sai da conta (apaga os tokens; mantém o Client ID colado). */
    fun logout() {
        prefs.edit().remove(KEY_ACCESS).remove(KEY_REFRESH).remove(KEY_EXPIRES_AT)
            .remove(KEY_VERIFIER).remove(KEY_STATE).apply()
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val out = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv + out, Base64.NO_WRAP)
    }

    private fun decrypt(stored: String): String {
        val bytes = Base64.decode(stored, Base64.NO_WRAP)
        require(bytes.size > IV_BYTES) { "token cifrado curto demais" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getKey(), GCMParameterSpec(GCM_TAG_BITS, bytes, 0, IV_BYTES))
        return cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES).toString(Charsets.UTF_8)
    }

    private fun getOrCreateKey(): SecretKey {
        getKey()?.let { return it }
        val spec = KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .setKeySize(256)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            .apply { init(spec) }.generateKey()
    }

    private fun getKey(): SecretKey? {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        return ks.getKey(KEY_ALIAS, null) as? SecretKey
    }

    private companion object {
        const val PREFS_NAME = "spotify_auth"
        const val KEY_CLIENT_ID = "client_id"
        const val KEY_ACCESS = "access_cipher"
        const val KEY_REFRESH = "refresh_cipher"
        const val KEY_EXPIRES_AT = "expires_at"
        const val KEY_VERIFIER = "pkce_verifier"
        const val KEY_STATE = "oauth_state"
        const val KEY_ALIAS = "mya_car_spotify"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val GCM_TAG_BITS = 128
    }
}
